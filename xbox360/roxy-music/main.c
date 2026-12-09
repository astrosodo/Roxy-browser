/*
 * Roxy Music 360 - a tiny offline music player for Xbox 360 (RGH/JTAG).
 * Built with xsdk: https://github.com/xenosworks/xsdk
 * Supports local OGG Vorbis and 16-bit PCM WAV from game:/, usb:/ and hdd:/.
 * No network, no accounts, no telemetry.
 */

#define STB_VORBIS_IMPLEMENTATION
#define STB_VORBIS_NO_STDIO
#include "stb_vorbis.c"

#include <ctype.h>
#include <dirent.h>
#include <stdbool.h>
#include <stdarg.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#include "xsdk/audio.h"
#include "xsdk/gpu.h"
#include "xsdk/kernel.h"
#include "xsdk/log.h"
#include "xsdk/present.h"
#include "xsdk/splash.h"
#include "xsdk/text.h"

enum {
    SPLASH_MS = 1500,
    BUFFERS = 2,
    SWAP_INTERVAL = 1,
    BEGIN_TIMEOUT_MS = 5000,
    MAX_TRACKS = 64,
    MAX_PATH = 256,
    MAX_DECODE_FLOATS = 12000000,
};

static char tracks[MAX_TRACKS][MAX_PATH];
static uint32_t track_count;
static int32_t current_track = -1;

static float *pcm;
static uint32_t pcm_count;
static uint32_t pcm_pos;
static bool playing;
static bool auto_next = true;
static float volume = 0.80f;
static char status_line[512];

static void logf_line(const char *fmt, ...)
{
    char buf[512];
    va_list args;
    va_start(args, fmt);
    vsnprintf(buf, sizeof buf, fmt, args);
    va_end(args);
    xsdk_log_write("roxy: %s", buf);
}

static bool ends_with_ext(const char *name, const char *ext)
{
    const size_t n = strlen(name);
    const size_t e = strlen(ext);
    if (n <= e)
        return false;
    for (size_t i = 0; i < e; i++) {
        if (tolower((unsigned char)name[n - e + i]) != tolower((unsigned char)ext[i]))
            return false;
    }
    return name[n - e - 1] == '.';
}

static void add_track(const char *dir, const char *name)
{
    if (track_count >= MAX_TRACKS)
        return;
    if (!ends_with_ext(name, "ogg") && !ends_with_ext(name, "wav"))
        return;
    snprintf(tracks[track_count], MAX_PATH, "%s/%s", dir, name);
    track_count++;
}

static void scan_dir(const char *dir)
{
    DIR *d = opendir(dir);
    if (!d)
        return;
    struct dirent *entry;
    while ((entry = readdir(d)) != NULL) {
        if (entry->d_name[0] == '.')
            continue;
        add_track(dir, entry->d_name);
    }
    closedir(d);
}

static void scan_tracks(void)
{
    static const char *dirs[] = {
        "game:", "game:/music", "usb:", "usb:/music", "usb0:/music",
        "hdd:", "hdd:/music",
    };
    for (uint32_t i = 0; i < sizeof dirs / sizeof dirs[0]; i++)
        scan_dir(dirs[i]);
    for (uint32_t i = 1; i < track_count; i++) {
        char key[MAX_PATH];
        strcpy(key, tracks[i]);
        uint32_t j = i;
        while (j > 0 && strcmp(tracks[j - 1], key) > 0) {
            strcpy(tracks[j], tracks[j - 1]);
            j--;
        }
        strcpy(tracks[j], key);
    }
    logf_line("found %u tracks", (unsigned)track_count);
}

static float *resample_to_48k(const float *src, uint32_t src_n, uint32_t src_rate, uint32_t *out_n)
{
    if (src_rate == 0 || src_n == 0) {
        *out_n = 0;
        return NULL;
    }
    uint64_t out = (uint64_t)src_n * 48000u / src_rate;
    if (out > MAX_DECODE_FLOATS)
        out = MAX_DECODE_FLOATS;
    if (out == 0) {
        *out_n = 0;
        return NULL;
    }
    float *dst = (float *)malloc((size_t)out * sizeof(float));
    if (!dst) {
        *out_n = 0;
        return NULL;
    }
    for (uint64_t i = 0; i < out; i++) {
        double p = (double)i * src_rate / 48000.0;
        uint32_t a = (uint32_t)p;
        if (a >= src_n)
            a = src_n - 1;
        uint32_t b = a + 1;
        if (b >= src_n)
            b = a;
        double f = p - a;
        dst[i] = (float)(src[a] * (1.0 - f) + src[b] * f);
    }
    *out_n = (uint32_t)out;
    return dst;
}

static bool load_wav(const unsigned char *data, size_t size)
{
    if (size < 44 || memcmp(data, "RIFF", 4) || memcmp(data + 8, "WAVE", 4))
        return false;
    uint16_t channels = 0, bits = 0;
    uint32_t rate = 0;
    const unsigned char *samples = NULL;
    uint32_t sample_bytes = 0;
    uint32_t pos = 12;
    while (pos + 8 <= size) {
        uint32_t len = (uint32_t)data[pos + 4] | (uint32_t)data[pos + 5] << 8 |
                       (uint32_t)data[pos + 6] << 16 | (uint32_t)data[pos + 7] << 24;
        if (pos + 8 + len > size)
            break;
        if (!memcmp(data + pos, "fmt ", 4) && len >= 16) {
            const unsigned char *f = data + pos + 8;
            channels = (uint16_t)(f[2] | f[3] << 8);
            rate = (uint32_t)f[4] | (uint32_t)f[5] << 8 | (uint32_t)f[6] << 16 | (uint32_t)f[7] << 24;
            bits = (uint16_t)(f[14] | f[15] << 8);
        } else if (!memcmp(data + pos, "data", 4)) {
            samples = data + pos + 8;
            sample_bytes = len;
        }
        pos += 8 + len + (len & 1u);
    }
    if (!samples || bits != 16 || (channels != 1 && channels != 2) || !rate)
        return false;
    uint32_t frames = sample_bytes / (2u * channels);
    if (frames == 0 || frames > MAX_DECODE_FLOATS)
        return false;
    float *mono = (float *)malloc((size_t)frames * sizeof(float));
    if (!mono)
        return false;
    for (uint32_t i = 0; i < frames; i++) {
        int32_t sum = 0;
        for (uint32_t c = 0; c < channels; c++) {
            uint32_t off = (i * channels + c) * 2;
            int16_t v = (int16_t)(samples[off] | samples[off + 1] << 8);
            sum += v;
        }
        mono[i] = (float)sum / (32768.0f * channels);
    }
    pcm = resample_to_48k(mono, frames, rate, &pcm_count);
    free(mono);
    return pcm != NULL;
}

static bool load_ogg(const unsigned char *data, size_t size)
{
    int err = 0;
    stb_vorbis *v = stb_vorbis_open_memory(data, (int)size, &err, NULL);
    if (!v)
        return false;
    stb_vorbis_info info = stb_vorbis_get_info(v);
    if (info.channels < 1 || info.channels > 2 || info.sample_rate == 0) {
        stb_vorbis_close(v);
        return false;
    }
    float *mono = (float *)malloc((size_t)MAX_DECODE_FLOATS * sizeof(float));
    float *tmp = (float *)malloc(4096u * (size_t)info.channels * sizeof(float));
    if (!mono || !tmp) {
        free(mono);
        free(tmp);
        stb_vorbis_close(v);
        return false;
    }
    uint32_t total = 0;
    for (;;) {
        int got = stb_vorbis_get_samples_float_interleaved(
            v, info.channels, tmp, (int)(4096u * (uint32_t)info.channels));
        if (got <= 0)
            break;
        uint32_t frames = (uint32_t)got;
        for (uint32_t i = 0; i < frames && total < MAX_DECODE_FLOATS; i++) {
            float sum = 0.0f;
            for (int c = 0; c < info.channels; c++)
                sum += tmp[i * (uint32_t)info.channels + (uint32_t)c];
            mono[total++] = sum / info.channels;
        }
        if (total >= MAX_DECODE_FLOATS)
            break;
    }
    free(tmp);
    stb_vorbis_close(v);
    pcm = resample_to_48k(mono, total, (uint32_t)info.sample_rate, &pcm_count);
    free(mono);
    return pcm != NULL;
}

static const char *track_name(void)
{
    if (current_track < 0 || (uint32_t)current_track >= track_count)
        return "none";
    const char *p = tracks[current_track];
    const char *slash = strrchr(p, '/');
    return slash ? slash + 1 : p;
}

static void load_track(int32_t index)
{
    if (track_count == 0)
        return;
    if (index < 0)
        index = (int32_t)track_count - 1;
    if ((uint32_t)index >= track_count)
        index = 0;
    free(pcm);
    pcm = NULL;
    pcm_count = 0;
    pcm_pos = 0;

    FILE *file = fopen(tracks[index], "rb");
    if (!file) {
        logf_line("open failed: %s", tracks[index]);
        return;
    }
    if (fseek(file, 0, SEEK_END) != 0) {
        fclose(file);
        return;
    }
    long length = ftell(file);
    if (length < 0 || length > 200 * 1024 * 1024) {
        fclose(file);
        return;
    }
    rewind(file);
    unsigned char *data = (unsigned char *)malloc((size_t)length);
    if (!data) {
        fclose(file);
        return;
    }
    size_t read = fread(data, 1, (size_t)length, file);
    fclose(file);

    bool ok = ends_with_ext(tracks[index], "ogg") ? load_ogg(data, read) : load_wav(data, read);
    free(data);
    if (ok) {
        current_track = index;
        playing = true;
        logf_line("playing %s (%u samples)", track_name(), (unsigned)pcm_count);
    } else {
        logf_line("decode failed: %s", tracks[index]);
    }
}

static void feed_audio(void)
{
    float *frame = NULL;
    const NTSTATUS status = xsdk_audio_next_frame(0, &frame);
    if (!NT_SUCCESS(status))
        return;
    for (uint32_t i = 0; i < XSDK_AUDIO_FRAME_FLOATS; i++)
        frame[i] = 0.0f;
    if (playing && pcm) {
        for (uint32_t s = 0; s < XSDK_AUDIO_FRAME_SAMPLES; s++) {
            float v = 0.0f;
            if (pcm_pos < pcm_count) {
                v = pcm[pcm_pos++] * volume;
            } else if (auto_next && track_count > 1) {
                load_track(current_track + 1);
                if (pcm && pcm_pos < pcm_count)
                    v = pcm[pcm_pos++] * volume;
            } else {
                playing = false;
            }
            frame[s] = v;                                  // front left
            frame[XSDK_AUDIO_FRAME_SAMPLES + s] = v;       // front right
        }
    }
    xsdk_audio_queue_frame();
}

static void draw_ui(uint32_t address, uint32_t width, uint32_t height)
{
    char line[256];
    xsdk_gpu_set_target(width, height);
    snprintf(line, sizeof line, "ROXY MUSIC 360  -  %s", playing ? "PLAYING" : "STOPPED");
    xsdk_text_draw(24, 24, 3, 0xFFB9A5FF, line);
    if (current_track >= 0) {
        snprintf(line, sizeof line, "Now: %s", track_name());
        xsdk_text_draw(24, 90, 2, 0xFFFFFFFF, line);
        snprintf(line, sizeof line, "Track %d / %u   Volume %u%%   %u s",
                 current_track + 1, (unsigned)track_count, (unsigned)(volume * 100.0f),
                 (unsigned)(pcm_count / 48000u));
        xsdk_text_draw(24, 140, 2, 0xFF9FE8DC, line);
    } else {
        xsdk_text_draw(24, 90, 2, 0xFFFF8080, "No OGG/WAV files found in game:/ usb:/ hdd:/");
    }
    xsdk_text_draw(24, height - 150, 2, 0xFFC8C0E0,
                   "A Play/Pause   X Next   Y Previous   LB/RB Volume   START Auto-next   BACK Exit");
    xsdk_text_draw(24, height - 110, 2, 0xFFC8C0E0,
                   "Put .ogg or .wav files in a 'music' folder on USB/HDD, or next to the XEX.");
    xsdk_text_draw(24, height - 70, 2, 0xFF8C82A8, "xsdk homebrew - runs on RGH/JTAG only");
    xsdk_gpu_resolve(address, width, height, 0xFF14101F);
}

int main(void)
{
    logf_line("Roxy Music 360 starting");
    xsdk_splash_show(SPLASH_MS);
    NTSTATUS status = xsdk_gpu_open();
    if (!NT_SUCCESS(status)) {
        logf_line("xsdk_gpu_open failed: 0x%08X", (unsigned)status);
        return 1;
    }
    uint32_t width = 0, height = 0;
    status = xsdk_present_open(XSDK_DISPLAY_720P, BUFFERS, SWAP_INTERVAL, &width, &height);
    if (!NT_SUCCESS(status)) {
        logf_line("xsdk_present_open failed: 0x%08X", (unsigned)status);
        xsdk_gpu_close();
        return 1;
    }
    status = xsdk_text_open();
    if (!NT_SUCCESS(status))
        logf_line("xsdk_text_open failed: 0x%08X", (unsigned)status);
    status = xsdk_audio_open(XSDK_AUDIO_FRAMES_AHEAD_DEFAULT);
    if (!NT_SUCCESS(status)) {
        logf_line("xsdk_audio_open failed: 0x%08X", (unsigned)status);
        xsdk_text_close();
        xsdk_present_close();
        xsdk_gpu_close();
        return 1;
    }

    scan_tracks();
    if (track_count > 0)
        load_track(0);

    uint32_t previous = 0;
    for (;;) {
        INPUT_STATE input = { 0 };
        if (XamInputGetState(0, 0, &input) == ERROR_SUCCESS) {
            const uint32_t buttons = input.gamepad.buttons;
            const uint32_t pressed = buttons & ~previous;
            if (pressed & INPUT_GAMEPAD_BACK)
                break;
            if (pressed & INPUT_GAMEPAD_A)
                playing = !playing;
            if (pressed & INPUT_GAMEPAD_X)
                load_track(current_track + 1);
            if (pressed & INPUT_GAMEPAD_Y)
                load_track(current_track - 1);
            if (pressed & INPUT_GAMEPAD_DPAD_DOWN)
                load_track(current_track + 1);
            if (pressed & INPUT_GAMEPAD_DPAD_UP)
                load_track(current_track - 1);
            if (pressed & INPUT_GAMEPAD_LEFT_SHOULDER)
                volume = volume > 0.1f ? volume - 0.1f : 0.0f;
            if (pressed & INPUT_GAMEPAD_RIGHT_SHOULDER)
                volume = volume < 0.9f ? volume + 0.1f : 1.0f;
            if (pressed & INPUT_GAMEPAD_START)
                auto_next = !auto_next;
            previous = buttons;
        }
        feed_audio();
        uint32_t address = 0;
        const NTSTATUS begin = xsdk_present_begin(&address, BEGIN_TIMEOUT_MS);
        if (!NT_SUCCESS(begin)) {
            logf_line("xsdk_present_begin failed: 0x%08X", (unsigned)begin);
            break;
        }
        draw_ui(address, width, height);
        xsdk_present_end();
    }

    xsdk_audio_close();
    xsdk_text_close();
    xsdk_present_close();
    status = xsdk_gpu_close();
    if (!NT_SUCCESS(status))
        logf_line("xsdk_gpu_close failed: 0x%08X", (unsigned)status);
    free(pcm);
    logf_line("done");
    return 0;
}
