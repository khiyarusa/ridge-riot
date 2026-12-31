# Ridge Riot — v12.0.0 (بازسازی / Rebuild)

## فارسی

**Ridge Riot v12.0.0** بازسازی کامل و سبک‌تر بازی روی موتور Canvas + هسته فیزیک Kotlin/Rust است.
همین بسته (`com.qoder.climbcar`) جای نسخه قبلی را می‌گیرد و سیو v5 با مهاجرت خودکار به Save v2 منتقل می‌شود؛
سکه‌ها، ماشین‌ها، رکوردها و نشان‌ها حفظ می‌شوند. بازی کاملاً آفلاین است: بدون تبلیغ، بدون خرید درون‌برنامه‌ای،
بدون حساب کاربری و بدون مجوز شبکه؛ تنها مجوز `android.permission.VIBRATE` است.

### تازه‌ها و بهبودها
- **۱۲ ماشین** با شاسی و فیزیک جدا (جرم، مرکز جرم، دیفرانسیل FWD/RWD/AWD، تایر، تعلیق) + ۶ خط تیونینگ ۱۰ سطحی + گاراژ چرخان و رنگ/طرح/رینگ/بار سقف/کلاه و لباس راننده.
- **۸ محیط** (چمن، کویر، برف، جنگل، دره، ساحل، آتشفشان، شهر شبانه) با پالت ۱۳ رنگی، آب‌وهوا، شب‌وروز، خطر و نردبان ۵ هدفه.
- **۸ حالت بازی**: کلاسیک، نردبان مرحله با ستاره، چالش روزانه، چالش هفتگی، هجوم سکه ۳۵ ثانیه‌ای، بقا، جام قهرمانی ۴ دوره، سوخت و نیترو.
- **شبح و رکورد**: ضبط و پخش شبح، کد اشتراک/خروجی و ورود، جدول رکورد محلی برای هر محیط/حالت/ماشین، نمودار دورها.
- **اقتصاد و نشان‌ها**: سکه + الماس، دفترکل، ۵۵ نشان، سینک‌های ظاهری، شبیه‌سازی تعادل ضدگرایند.
- **صدا و لرزش**: محیط و تم هر محیط، موتور دولایه، داکینگ، الگوهای لرزش؛ کلید جدا برای موسیقی/محیط.
- **دسترس‌پذیری**: فیلتر کوررنگی، کنتراست بالا، حرکت کم، پدال چپ‌دست/بزرگ، اندازه متن، کیبورد و گیم‌پد.
- **ادیتور مسیر**: ساخت/تست/ذخیره و کد اشتراک مسیرهای سفارشی.
- **بهینه‌سازی**: سطح «فوق‌سبک»، مسیر ۱۲۰ هرتز، فرمان‌دهنده فریم با هیسترزیس، قوانین پروفایل پایه در APK.
- **گرافیک و فیزیک تأییدشده حفظ و غنی‌تر شد**: بافت واقعی خاک، سایه تماس هم‌جهت، پارالاکس لایه‌ای، ذرات متناسب لغزش، تعلیق مستقل هر چرخ و فیزیک گشتاور/چسبندگی.

### بسته‌ها و اندازه‌ها
- APK یونیورسال ≤ 2.0MB، AAB ≤ 1.6MB، صدا 131,154 بایت، فونت 151,524 بایت.
- `SHA256SUMS` کنار APK و AAB در صفحه ریلیز قرار دارد.

### صداقت امضا / Signing honesty
این ریلیز با **کلید debug اندروید** امضا شده است تا روی نسخه قبلی نصب و ارتقا پیدا کند.
کلید انتشار تولیدی (Play/مالک امضا) در این محیط در دسترس نبود؛ بنابراین برای امضای تولیدی **signed: false**
(نیازمند کلید مالک) است. خروجی AAB نیز با همان کلید debug ساخته شده و برای بارگذاری در Play باید با کلید مالک
دوباره امضا شود. هیچ کلید خصوصی جدیدی تولید یا ادعای امضای تولیدی نشده است.

### یادداشت اندازه‌گیری
اسکرین‌شات‌ها و اعداد عملکرد با رندر واقعی Canvas روی میزبان JVM/CI (Robolectric native graphics) گرفته شده‌اند،
نه دستگاه فیزیکی یا امولاتور. اعداد دستگاه را روی گوشی خودتان بسنجید.

---

## English

**Ridge Riot v12.0.0** is the lighter, maximum rebuild on the Canvas renderer with a Kotlin/Rust physics core.
The package id stays `com.qoder.climbcar`; v5 saves migrate automatically to checksummed Save v2, preserving
coins, cars, records and achievements. The game is fully offline: no ads, no IAP, no account, no network
permission; only `android.permission.VIBRATE` is requested.

### Highlights
- **12 vehicles** with distinct chassis/physics (mass, centre of mass, FWD/RWD/AWD, tyres, suspension), 6 ten-level tuning lines, rotating garage and paint/decal/wheel/cargo/helmet/outfit customization.
- **8 biomes** (meadow, desert, snow, forest, canyon, coast, volcano, neon city) with 13-colour palettes, weather, day/night, hazards and five-step goal ladders.
- **8 game modes**: endless, star stage ladder, daily, weekly, 35 s coin rush, survival, four-round cup, fuel & nitro.
- **Ghost & records**: record/replay ghost, checksummed share/export/import code, local leaderboards per biome/mode/vehicle, run-history graph.
- **Economy & badges**: coins + gems, ledger logging, 55 achievements, cosmetic sinks, anti-grind balance simulation.
- **Audio & haptics**: per-biome ambience/music, layered engine, ducking, waveform haptic patterns, separate music toggle.
- **Accessibility**: colorblind filters, high contrast, reduced motion, left-handed/large pedals, text scale, keyboard and gamepad.
- **Track editor**: build, test drive, save and share custom track codes.
- **Performance**: Ultra-Light preset, 120 Hz budget path, hysteresis frame governor, packaged baseline-profile rules.

### Artifacts
- Universal release APK and release AAB with a `SHA256SUMS` file attached to the GitHub release.

### Signing honesty
This release is **debug-signed** so it installs as an in-place upgrade over the previous version. The
production/play signing owner key was not available in this environment, so production signing is
**signed: false** (owner key required). The AAB is built with the same debug key and must be re-signed with
the owner key before Play upload. No private key was fabricated and no production signature is claimed.

### Measurement note
Screenshots and performance numbers come from real Canvas rendering on the JVM/CI host (Robolectric native
graphics), not a physical device or emulator. Measure device numbers on your own phone.
