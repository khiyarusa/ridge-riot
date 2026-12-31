package com.qoder.climbcar.i18n

import java.util.Locale

/**
 * Lightweight fa/en localization. Persian is the primary locale and the default;
 * English is a complete secondary catalog. The catalog is keyed by the Persian
 * source string so game/domain models stay free of Android imports and tests can
 * assert both directions deterministically.
 */
object Loc {

    @Volatile
    var english: Boolean = false

    fun setLocale(tag: String) {
        english = tag == "en"
    }

    /** Pick a string for the active locale. */
    fun pick(fa: String, en: String): String = if (english) en else fa

    /** Translate a complete Persian UI string (used by [com.qoder.climbcar.render.Fa.text]). */
    fun translate(fa: String): String {
        if (!english) return fa
        EN[fa]?.let { return it }
        return asciiDigits(fa)
    }

    fun text(fa: String): String =
        if (english) translate(fa) else com.qoder.climbcar.render.Fa.text(fa)

    fun number(value: Int): String =
        if (english) value.toString() else com.qoder.climbcar.render.Fa.number(value)

    fun decimal(value: Float, decimals: Int = 1): String =
        if (english) String.format(Locale.US, "%.${decimals}f", value)
        else com.qoder.climbcar.render.Fa.decimal(value, decimals)

    private fun asciiDigits(text: String): String {
        if (text.isEmpty()) return text
        val out = StringBuilder(text.length)
        for (ch in text) {
            when (ch) {
                in '\u06F0'..'\u06F9' -> out.append(('0' + (ch - '\u06F0')))
                in '\u0660'..'\u0669' -> out.append(('0' + (ch - '\u0660')))
                '\u066B', '\u066C' -> out.append('.')
                else -> out.append(ch)
            }
        }
        return out.toString()
    }

    private val EN: Map<String, String> = mapOf(
        // Driver / dialogs
        "راننده بی‌نام" to "Nameless Driver",
        "اسمت رو بنویس" to "Write your name",
        "اسم راننده" to "Driver name",
        "ذخیره" to "Save",
        "بی‌خیال" to "Cancel",
        "پاک کردن همه‌چیز؟" to "Erase everything?",
        "همه سکه‌ها، ماشین‌ها، رکوردها و نشان‌ها می‌رن. اسم و تنظیمات می‌مونه. مطمئنی؟" to
            "All coins, cars, records and badges will be gone. Your name and settings stay. Are you sure?",
        "آره، پاک کن" to "Yes, erase it",
        "نه، ولش کن" to "No, leave it",
        "آموزش دوباره روشن شد؛ از اول یاد بگیر." to "Tutorial re-enabled. Learn the ropes again.",

        // Cars
        "مرجانی" to "Coral",
        "نعنایی" to "Mint",
        "نیمه‌شب" to "Midnight",
        "شن‌نشین" to "Sandstorm",
        "شبح" to "Ghost",
        "وانت" to "Pickup",
        "جیپ" to "Jeep",
        "باگی" to "Buggy",
        "هیولا" to "Monster",
        "رالی" to "Rally",
        "برف‌رو" to "Snowmobile",
        "ماه‌نورد" to "Moon Buggy",
        "گیربکس" to "Gearbox",
        "آیرو / وزن" to "Aero / weight",
        "تزیین" to "Styling",
        "تزیین ماشین و راننده" to "Car & driver styling",
        "رنگ بدنه" to "Body paint",
        "رنگ سقف" to "Roof colour",
        "رنگ لهجه" to "Accent colour",
        "طرح بدنه" to "Body decal",
        "رینگ چرخ" to "Wheel style",
        "بار سقف" to "Roof cargo",
        "کلاه راننده" to "Driver helmet",
        "لباس راننده" to "Driver outfit",
        "کارخانه" to "Factory",
        "بدون طرح" to "None",
        "نوار مسابقه" to "Racing stripe",
        "شعله" to "Flames",
        "شطرنجی" to "Checker",
        "استتار" to "Camo",
        "شماره" to "Number",
        "فولادی" to "Steel",
        "طلایی" to "Gold",
        "آفرود" to "Off-road",
        "نئون" to "Neon",
        "خالی" to "Empty",
        "قوطی سوخت" to "Jerry can",
        "زاپاس" to "Spare wheel",
        "جادونی" to "Roof box",
        "چراغ سقفی" to "Roof lights",
        "پرچم" to "Flag",
        "کلاسیک" to "Classic",
        "خط‌دار" to "Striped",
        "افعی" to "Viper",
        "ویزور" to "Visor",
        "مکانیک" to "Mechanic",
        "کویری" to "Desert",
        "مسابقه‌ای" to "Racer",

        // Biomes
        "چمن" to "Meadow",
        "خاک نرم، تپه‌های شیطون" to "Soft dirt and cheeky hills",
        "کویر" to "Desert",
        "گرم و خشک، رمپ‌های کثیف" to "Hot and dry, nasty ramps",
        "برف" to "Snow",
        "لیز و خائن، ترمز یادت نره" to "Slippery and sneaky, don't forget the brake",
        "جنگل" to "Forest",
        "مه جنگل و ریشه‌های خیس" to "Forest mist and wet roots",
        "دره" to "Canyon",
        "صخره‌های سرخ و باد کانیون" to "Red rocks and canyon wind",
        "ساحل" to "Coast",
        "موج و شن خیس، باد شرجی" to "Waves, wet sand and salt breeze",
        "آتشفشان" to "Volcano",
        "خاکستر داغ و رمپ‌های گدازه‌ای" to "Hot ash and lava ramps",
        "شهر شبانه" to "Neon City",
        "پیچ‌های نئونی و بارون شبانه" to "Neon chicanes and night rain",
        "بدون خطر" to "Clear",
        "یخ لیز" to "Black ice",
        "آب‌گذر" to "Water crossing",
        "چاله گِل" to "Mud pit",
        "ریزش سنگ" to "Rockfall",
        "باد کناری" to "Crosswind",
        "خاکستر داغ" to "Hot ash",
        "پیچ شهری" to "City chicane",
        "سپیده" to "Dawn",
        "روز" to "Noon",
        "غروب" to "Dusk",
        "شب" to "Night",
        "کلاسیک" to "Endless",
        "نردبان مرحله" to "Stage ladder",
        "چالش روزانه" to "Daily challenge",
        "چالش هفتگی" to "Weekly challenge",
        "هجوم سکه" to "Coin rush",
        "بقا" to "No-crash survival",
        "جام قهرمانی" to "Championship cup",
        "سوخت و نیترو" to "Fuel & nitro",
        "دور آزاد بی‌پایان با باک سوخت" to "Classic open-ended run with a fuel tank",
        "پنج پله ستاره‌دار برای هر محیط" to "Five star-rated steps per biome",
        "چالش یکتای هر روز میلادی" to "One deterministic challenge per UTC day",
        "چالش هفت‌روزه با جایزه بزرگ‌تر" to "Seven-day challenge with a bigger payout",
        "۳۵ ثانیه‌ای؛ دو برابر سکه و گاز تمام" to "35 seconds; double coins and full throttle",
        "بدون داغونی تا ۶۰۰ متر" to "No crash up to 600 m",
        "چهار دور قهرمانی؛ هدف هر دور ۴۲۰ متر" to "Four cup rounds; 420 m target per round",
        "باک سوخت + کپسول نیترو و بوست" to "Fuel tank + nitro cans and boost",
        "زمان تموم شد!" to "Time's up!",
        "زمان هجوم سکه تموم شد! دفعه بعد تندتر بکوب." to "Coin rush time is up! Hit it faster next time.",
        "سوخت تموم شد!" to "Out of fuel!",
        "نیترو +" to "Nitro +",
        "چالش هفتگی زدی! +" to "Weekly challenge cleared! +",
        "جام: دور رد شد! +" to "Cup: round cleared! +",

        // Achievements
        "پای اول" to "First Step",
        "۱۰۰ متر رو یه‌نفس بزن." to "Hit 100 m in one breath.",
        "کوهنورد" to "Climber",
        "به ۵۰۰ متر برس." to "Reach 500 m.",
        "خط‌الرأس" to "Ridgeline",
        "۱ کیلومتر کامل. جدی می‌گی؟" to "A whole kilometre. You serious?",
        "بیمار راه" to "Road Fiend",
        "۲ کیلومتر بدون اینکه بمیری." to "2 km without crashing.",
        "معتاد" to "Hooked",
        "۱۰ دور بازی کن." to "Play 10 runs.",
        "جاودانه" to "Legend",
        "۵۰ دور. دیگه برو بیرون یه هوایی بخور." to "50 runs. Go outside and get some air.",
        "جیب‌بر" to "Pocket Picker",
        "۱۰۰ سکه جمع کن." to "Collect 100 coins.",
        "پول‌دار" to "Moneybags",
        "۵۰۰ سکه. حالا برو یه ماشین بخر." to "500 coins. Now go buy a car.",
        "پرحرف" to "Windbag",
        "۶۰ ثانیه جمع پرواز کن." to "Log 60 seconds of air time.",
        "پرش‌کار" to "Jumper",
        "۵۰ پرش ثبت کن." to "Log 50 jumps.",
        "گردان" to "Spinner",
        "۱۰ چرخش هوایی بزن." to "Pull off 10 air flips.",
        "کلکسیونر" to "Collector",
        "همه ماشین‌های گاراژ رو بخر." to "Buy every car in the garage.",
        "فاتح" to "Champion",
        "هر سه هدف محیط‌ها رو بزن." to "Clear all three biome goals.",
        "موشک" to "Rocket",
        "به ۸۰ کیلومتر بر ساعت برس." to "Reach 80 km/h.",
        "۱۰۰" to "100",
        "۵۰۰" to "500",
        "۱k" to "1k",
        "۲k" to "2k",
        "۱۰" to "10",
        "۵۰" to "50",
        "۶۰" to "60",
        "۳" to "3",
        "۸۰" to "80",

        // Quality presets
        "سبک" to "Light",
        "سبک؛ آسمان ۳ لایه، بدون رد لاستیک." to "Light: 3 sky layers, no tyre marks.",
        "متعادل" to "Balanced",
        "۴ لایه آسمان، رد لاستیک و جزئیات متوسط." to "4 sky layers, tyre marks and medium detail.",
        "بالا" to "High",
        "۵ لایه، سایه، رد لاستیک و جزئیات کامل." to "5 layers, shadows, tyre marks and full detail.",
        "فوق‌العاده" to "Ultra",
        "۶ لایه، ریزترین جزئیات و حداکثر افکت." to "6 layers, finest detail and maximum effects.",

        // Tabs / home / garage
        "خانه" to "Home",
        "گاراژ" to "Garage",
        "پروفایل" to "Profile",
        "نشان‌ها" to "Badges",
        "تنظیمات" to "Settings",
        "راهنما" to "Guide",
        "کوه رو بزن، غرورت رو ببر" to "Climb the hill, take your pride",
        "چالش امروز" to "Today's Challenge",
        "ماشینِ تو" to "Your Car",
        "شتاب" to "Acceleration",
        "چسبندگی" to "Grip",
        "گاز" to "Throttle",
        "سرعت نهایی" to "Top Speed",
        "برای عوض کردن، برو گاراژ" to "Go to the garage to switch",
        "دور" to "Runs",
        "رکورد" to "Best",
        "نشان" to "Badges",
        "سکه‌ها رو خرج کن، غرورت رو بالا ببر. ماشین بعدی همیشه شاخ‌تره." to
            "Spend your coins, raise your pride. The next car is always cooler.",
        "سوارش شو، همین الان" to "Hop in, right now",
        "مال خودته • انتخاب کن" to "Yours • select it",
        "تغییر نام" to "Edit name",
        "بهترین مسافت" to "Best distance",
        "کل مسافت" to "Total distance",
        "سکه کسب‌شده" to "Coins earned",
        "دورها" to "Runs",
        "پرش‌ها" to "Jumps",
        "چرخش‌ها" to "Flips",
        "زمان پرواز" to "Air time",
        "سرعت رکورد" to "Top speed",
        "هنوز هیچ نشانی نداری؛ اولین ۱۰۰ متر رو بزن." to "No badges yet. Go hit your first 100 m.",
        "متر" to "m",
        " متر" to " m",

        // Garage upgrades
        "موتور" to "Engine",
        "تایر" to "Tyres",
        "تعلیق" to "Suspension",
        "باک سوخت" to "Fuel tank",
        "فول" to "MAX",
        "قدرت" to "Power",
        "سوار" to "Equipped",
        "مال خودته" to "Owned",

        // Settings / guide
        "صدا و کنترل" to "Sound & Controls",
        "گرافیک" to "Graphics",
        "زبان" to "Language",
        "فارسی" to "Persian",
        "انگلیسی" to "English",
        "افکت صوتی" to "Sound Effects",
        "موتور، برخورد، سکه و رابط" to "Engine, crashes, coins and UI",
        "لرزش" to "Haptics",
        "بازخورد لمسی ماشین" to "Tactile car feedback",
        "منحنی پدال گاز و ترمز" to "Pedal curve",
        "نرم" to "Soft",
        "شروع آرام" to "Gentle low end",
        "عادی" to "Normal",
        "تعادل" to "Balanced",
        "تیز" to "Sharp",
        "واکنش سریع" to "Snappy",
        "پیشنهاد: حساسیت عادی برای اکثر گوشی‌ها." to "Tip: Normal suits most phones.",
        "گرافیک سنگین‌تر = جزئیات بیشتر، باتری کمتر." to "Heavier graphics = more detail, less battery.",
        "آموزش از اول" to "Restart tutorial",
        "پاک کردن پیشرفت" to "Erase progress",
        "سطح گرافیک" to "Graphics quality",
        "خودکار" to "Auto",
        "تغییر گرافیک همون لحظه اعمال می‌شه." to "Graphics changes apply immediately.",
        "قدم اول" to "Step one",
        "گاز و ترمز، دو اسلایدر کناری" to "Throttle and brake, two corner sliders",
        "اسلایدر گاز پایین-راست و ترمز پایین-چپه؛ انگشتت رو بکش بالا تا همون مقدار دقیق بمونه." to
            "Gas slider sits bottom-right, brake bottom-left; drag up and hold to set an exact amount.",
        "انگشتت رو روی دستگیره نگه دار؛ همون مقدار ثابت می‌مونه و با ول کردن آروم برمی‌گرده صفر." to
            "Hold the thumb at a spot and that exact value stays put; let go and it springs back to zero.",
        "دو انگشت با هم اوکیه؛ گاز و ترمز هم‌زمان هم آزاده." to
            "Two thumbs are fine; gas and brake work together.",
        "منحنی پدال رو از تنظیمات عوض کن؛ اول عادی رو امتحان کن." to
            "Change the pedal curve in Settings; try Normal first.",
        "قدم دوم" to "Step two",
        "تو هوا، گاز دماغه را بالا می‌برد" to "In the air, gas pitches the nose up",
        "گاز میله را عقب می‌برد (دماغه بالا) و ترمز دماغه را پایین می‌آورد." to "Gas rotates the nose up, brake rotates it down; authority follows the slider.",
        "قدرت چرخش دقیقاً به درصد اسلایدر بستگی دارد؛ کم یا زیادش کن تا صاف فرود بیایی." to "Pitch torque is proportional to slider percent; feather it to level out for landing.",
        "سرعت و زاویه‌ی لحظه‌ی پرش، مسیر فرود رو تعیین می‌کنن." to "Speed and angle at takeoff decide the landing.",
        "فرود با دماغه یا سقف روی زمین = داغون شدن؛ قبل از رسیدن به زمین زاویه را صاف کن." to "Landing nose-first or on the roof wrecks the car; level out before touchdown.",
        "برای فرود صاف، زاویه رو با چشم بخون، نه با انگشت." to "Read the angle for a flat landing with your eyes, not your thumb.",
        "قدم سوم" to "Step three",
        "دنده، دور موتور و چسبندگی" to "Gears, revs and grip",
        "گیربکس خودکاره؛ ولی الکی گاز نده. تو دور درست، کشش بهتره." to "The gearbox is automatic, but don't mash it. Traction is best at the right revs.",
        "نزدیک خط قرمز، دنده عوض می‌شه و یه لحظه گاز قطع می‌شه." to "Near the redline it shifts and cuts power for a moment.",
        "چرخِ بیش‌ازحد چرخیده دود می‌کنه؛ یعنی نیرو هدر می‌ره." to "An over-spinning wheel smokes: power is wasted.",
        "برف لیزه، کویر خشکه، چمن نرم. گاز رو با سطح هماهنگ کن." to "Snow is icy, desert is dry, meadow is soft. Match throttle to the surface.",
        "ترمز ناگهانی روی سرازیری، چرخ رو قفل می‌کنه." to "Hard braking downhill locks the wheels.",
        "قدم چهارم" to "Step four",
        "سکه، هدف، چالش روزانه" to "Coins, goals, daily challenge",
        "هر ۱۰۰ متر ۳ سکه می‌ده؛ هر محیط یه هدف بزرگ با جایزه داره." to "Every 100 m pays 3 coins; each biome has a big goal reward.",
        "چالش روزانه هر روز عوض می‌شه و جایزه‌ش مستقیم می‌ره تو جیبت." to "The daily challenge changes every day and pays straight into your pocket.",
        "نشان‌ها خودکار باز می‌شن؛ پاداششون رو از دست نده." to "Badges unlock automatically; don't miss their rewards.",
        "با سکه ماشین بخر؛ شبح آخر خطه، براش بجنگ." to "Buy cars with coins; Ghost is the endgame, earn it.",
        "داغون شدی؟ دوباره بزن. کوه که فرار نمی‌کنه." to "Crashed? Go again. The hill isn't going anywhere.",
        "قبلی" to "Previous",
        "بعدی" to "Next",
        "فهمیدم" to "Got it",
        "کنترل: صفر" to "Control: zero",
        "دور موتور" to "Engine revs",
        "با این ماشین بزن بریم" to "Let's go with this car",
        "بریم تو کوه" to "Let's hit the hill",
        "ادامه بده" to "Keep going",
        "ذخیره شد، بریم" to "Saved, let's go",
        "فهمیدم، بریم" to "Got it, let's go",
        "بزن بریم" to "Let's ride",

        // HUD / run overlays
        "مسافت" to "Distance",
        "هدف زده شد" to "Goal cleared",
        "ترمز" to "Brake",
        "تو هوا" to "AIRBORNE",
        "کنترل ۰٪" to "Control 0%",
        "زدیش!" to "CLEARED!",
        "هدف" to "GOAL",
        "یه نفس بگیر" to "Take a breath",
        "بازی وایساد، ماشین منتظرته. عجله نکن." to "Game paused, your car is waiting. No rush.",
        "از اول بزن" to "Restart",
        "برو گاراژ" to "Back to garage",
        "تو هوا: گاز = دماغه بالا • ترمز = دماغه پایین" to "In the air: gas = nose up • brake = nose down",
        "جایزه این محیط رو گرفتی، برو بعدی!" to "Biome reward claimed. On to the next!",
        "سکه" to "Coins",
        "بهترین پرش" to "Best jump",
        "داغون شدی!" to "WRECKED!",
        "سقف خورد زمین. ماشین و غرورت هر دو داغون؛ گند زدی، داداش." to
            "Roof hit the dirt. Car and pride are both wrecked; that one was rough.",
        "اون‌قدر چرخیدی که خودت هم گم شدی. این چرخش کوفتی به دردت نمی‌خورد." to
            "You spun so long you lost track. That flip was not worth it.",
        "سرعت بود یا بی‌احتیاطی؟ فرقی نداره؛ بلند شو، قراضه رو بکش بالا." to
            "Speed or carelessness? Doesn't matter; get up and haul that wreck out.",
        "این دور رفت" to "Run over",
        "رکورد جدید! حالشو ببر" to "New record! Enjoy it",
        "سکه جمع‌شده" to "Coins picked up",
        "جایزه" to "Bonus",
        "حرکات" to "Tricks",
        "چرخش" to "Flips",
        "بهترین هوا" to "Best air",
        "هدف محیط رو زدی! جایزه‌ش رو گرفتی." to "Biome goal cleared! Reward collected.",
        "دوباره بزن" to "Go again",
        "نکته: تو هوا با گاز دماغه را بالا و با ترمز پایین بیاور؛ فرود صاف جایزه دارد." to
            "Tip: in the air gas pitches nose-up and brake nose-down; a flat landing pays a bonus.",
        "RIDGE RIOT • نسخه ۱۲٫۰" to "RIDGE RIOT • v12.0",
        "جعبه +۱" to "Crate +1",

        // Tips
        "تو هوا گاز دماغه را بالا و ترمز پایین می‌آورد؛ زاویه فرود را تنظیم کن." to "In the air gas pitches nose-up and brake nose-down; set your landing angle.",
        "گاز زیاد روی شیب = چرخش چرخ و کم شدن چسبندگی؛ تا می‌تونی آروم بکش." to "Too much gas on a climb spins the wheels and loses grip; feather it.",
        "گاز و ترمز دو اسلایدرن؛ مقدار کم رو نگه دار، ول نکن." to "Gas and brake are sliders; hold a small amount and don't let go.",
        "ترمز روی شن و برف دیر می‌گیره؛ زودتر بکوب روش." to "Brakes bite late on sand and snow; get on them earlier.",
        "دنده خودکاره، ولی RPM رو ببین؛ تو دور درست گاز بده." to "Gears are automatic, but watch RPM; feed throttle in the right band.",
        "هر ۱۰۰ متر سکه می‌ده. برو یه ماشین شاخ بخر." to "Every 100 m pays coins. Go buy a cooler car.",
        "سقف خورد یعنی داغون. فرود با زاویه صاف، پاداش داره." to "Roof contact means wrecked. Flat landings pay off.",

        // Ranks
        "تازه‌کار" to "Rookie",
        "کوه‌پیما" to "Climber",
        "راننده" to "Driver",
        "افسانه" to "Legend",
        "دیوانه" to "Maniac",

        // Coach / notices
        "اسلایدر سبز گاز رو پایین-راست آروم بکش بالا، داداش" to "Slide the green gas slider up a little, mate",
        "تو هوا گاز دماغه را بالا و ترمز پایین می‌آورد؛ آروم تنظیم کن" to "In the air gas pitches nose-up and brake nose-down; feather it",
        "تو هوا با گاز و ترمز زاویه را تنظیم کن؛ سقف یا دماغه اول = داغون." to "Use gas/brake to adjust air angle; roof or nose first = wrecked."
    )
}
