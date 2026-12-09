# Roxy Music 360 (homebrew XEX)

مشغّل موسيقى بسيط وعامل لـ **Xbox 360 معدّل (RGH/JTAG)**، مبني من الصفر باستخدام [xsdk](https://github.com/xenosworks/xsdk) المفتوح。

A small, actually usable offline music player for **modified Xbox 360 consoles (RGH/JTAG)**, built from scratch with the open-source [xsdk](https://github.com/xenosworks/xsdk).

## ما يفعله / What it does

- يقرأ ملفات **OGG Vorbis** و **WAV PCM 16-bit** من `game:` و `usb:` و `hdd:` (والمجلد `music`).
- يعرض قائمة المسارات، اسم الملف الحالي، رقم المسار، المدة، ومستوى الصوت على الشاشة.
- إخراج صوت 48 kHz عبر محرك الصوت في xsdk، مع تحويل التردد إلى 48 kHz.
- لا شبكة، لا حسابات، لا تتبّع.

## التحكم / Controls

| زر | الوظيفة |
|---|---|
| A | تشغيل / إيقاف مؤقت |
| X | المسار التالي |
| Y | المسار السابق |
| D-pad up/down | التالي / السابق |
| LB / RB | خفض / رفع الصوت |
| START | تشغيل تلقائي للمسار التالي |
| BACK | خروج |

## حدود مهمة / Limitations

- **يعمل فقط على كونسول معدّل RGH/JTAG** يستطيع تشغيل XEX غير موقّع. لا يعمل على كونسول عادي.
- يدعم OGG و WAV فقط؛ لا MP3 و لا بثّ إنترنت و لا YouTube Music (هذا ليس BitChord).
- هذا ليس بورتاً لـ BitChord: BitChord مبني على Rust/egui وواجهة YouTube Music، ولا يمكن تشغيله على Xbox 360.
- لم يُختبر على جهاز حقيقي؛ البناء فقط مؤكّد عبر GitHub Actions.

## البناء / Building

```sh
git clone https://github.com/xenosworks/xsdk.git ~/xsdk
cd ~/xsdk
PREFIX=$HOME/xsdk-gcc WORK=$HOME/xsdk-gcc-work JOBS=$(nproc) tools/toolchain/build.sh
make -j$(nproc) build/libxsdk.a
cmake -S xbox360/roxy-music -B build-x360 -G Ninja \
  -DCMAKE_TOOLCHAIN_FILE=$HOME/xsdk/cmake/xsdk.cmake \
  -DXSDK_TOOLCHAIN=$HOME/xsdk-gcc
cmake --build build-x360
# build-x360/roxy_music.xex
```

## التراخيص / Licenses

- كود المشغّل: MIT داخل هذا المشروع.
- [xsdk](https://github.com/xenosworks/xsdk): MIT.
- [stb_vorbis](https://github.com/nothings/stb): public domain / MIT — ملف `stb_vorbis.c` مضمّن كما هو.
