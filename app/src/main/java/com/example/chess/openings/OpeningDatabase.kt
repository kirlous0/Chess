package com.example.chess.openings

import com.example.chess.core.ChessPosition
import com.example.chess.core.FenCodec
import com.example.chess.core.Move
import com.example.chess.core.MoveGenerator
import com.example.chess.core.SanCodec

data class OpeningEntry(
    val eco: String,
    val nameEn: String,
    val nameAr: String,
    val movesSan: List<String>,
    val ideaEn: String,
    val ideaAr: String,
    val trapEn: String,
    val trapAr: String,
    val strengthsEn: String,
    val strengthsAr: String,
    val weaknessesEn: String,
    val weaknessesAr: String,
    val popularContinuations: List<String>,
    val masterGamesCount: Int,
    val finalFen: String
)

object OpeningDatabase {
    private data class RawOpening(
        val eco: String,
        val nameEn: String,
        val nameAr: String,
        val line: String,
        val ideaEn: String,
        val ideaAr: String,
        val trapEn: String,
        val trapAr: String,
        val strengthsEn: String,
        val strengthsAr: String,
        val weaknessesEn: String,
        val weaknessesAr: String,
        val continuations: List<String>,
        val masterCount: Int
    )

    private val RAW_ENTRIES = listOf(
        RawOpening(
            "C50", "Italian Game", "الافتتاح الإيطالي",
            "e4 e5 Nf3 Nc6 Bc4",
            "Targets the vulnerable f7 square while developing rapidly toward the center.",
            "يستهدف مربع f7 الضعيف مع انتشار سريع للقطع نحو المركز.",
            "Legal Trap & Fried Liver Attack if Black plays carelessly after ...Bc5 or ...Nf6.",
            "فخ ليغال وهجوم الكبد المقلي إذا لعب الأسود بإهمال بعد ...Bc5 أو ...Nf6.",
            "Fast development, flexible pawn center, easy king safety.",
            "انتشار سريع، مركز مرن، وأمان مبكر للملك.",
            "Can allow central ...d5 breaks if White delays c3.",
            "قد يسمح باختراق ...d5 إذا تأخر الأبيض في لعب c3.",
            listOf("Bc5", "Nf6", "Be7"), 48200
        ),
        RawOpening(
            "C53", "Giuoco Piano", "جوكو بيانو (اللعبة الهادئة)",
            "e4 e5 Nf3 Nc6 Bc4 Bc5 c3",
            "Prepares d4 to build a strong two-pawn center with tempo on the c5 bishop.",
            "يمهد لنقلة d4 لبناء مركز بيادق قوي مع كسب إيقاع على الفيل في c5.",
            "Early Nxc3 tricks if White skips O-O when e4 is hanging.",
            "خدع Nxc3 المبكرة إذا تجاهل الأبيض التبييت وترك بيدق e4 معلقًا.",
            "Rich positional maneuvering and clear plans on the kingside.",
            "مناورات استراتيجية غنية وخطط واضحة على جناح الملك.",
            "Slower tempo allows Black time to organize ...Nf6 and ...d6.",
            "الإيقاع الأبطأ يمنح الأسود وقتًا لتنظيم ...Nf6 و ...d6.",
            listOf("Nf6", "d6", "Qe7"), 29400
        ),
        RawOpening(
            "C60", "Ruy Lopez (Spanish Game)", "روي لوبيز (الافتتاح الإسباني)",
            "e4 e5 Nf3 Nc6 Bb5",
            "Pressures the c6 knight defending e5, aiming for long-term central domination.",
            "يضغط على حصان c6 المدافع عن e5 بهدف السيطرة المركزية طويلة المدى.",
            "Noah's Ark Trap where White's light-squared bishop gets trapped on b3.",
            "فخ سفينة نوح حيث يُحاصر فيل الأبيض في مربع b3.",
            "Enduring strategic pressure across all phases of the game.",
            "ضغط استراتيجي مستمر عبر جميع مراحل المباراة.",
            "Deep theory required against Berlin and Marshall defenses.",
            "يتطلب معرفة نظرية عميقة ضد دفاع برلين وهجوم مارشال.",
            listOf("a6", "Nf6", "Bc5", "f5"), 64100
        ),
        RawOpening(
            "C65", "Ruy Lopez: Berlin Defense", "روي لوبيز: دفاع برلين",
            "e4 e5 Nf3 Nc6 Bb5 Nf6",
            "Directly counterattacks e4 and seeks solid endgame structure.",
            "يهاجم بيدق e4 مباشرة ويسعى لهيكل نهاية صلب جدًا.",
            "Fishing Pole & quick ...Nxe4 traps if White misplaces pieces.",
            "أخطاء استعادة البيدق السريعة إذا أخطأ الأبيض في ترتيب القطع.",
            "Extraordinarily solid; neutralizes White's initiative.",
            "صلابة دفاعية فائقة تُحيّد مبادرة الأبيض.",
            "Black accepts doubled c-pawns in the main Berlin Endgame.",
            "يقبل الأسود بيادق c مضاعفة في نهاية برلين الشهيرة.",
            listOf("O-O", "d3", "Qe2"), 24300
        ),
        RawOpening(
            "B20", "Sicilian Defense", "الدفاع الصقلي",
            "e4 c5",
            "Creates immediate asymmetry, fighting for d4 with a flank pawn.",
            "يخلق عدم تماثل فوري ويقاتل على مربع d4 ببيدق جناحي.",
            "Smith-Morra & Wing Gambit traps punish greedy pawn grabbing.",
            "فخاخ جامبيت سميث-مورا تعاقب الأسود إذا تجاهل الانتشار.",
            "Highest winning chances for Black against 1.e4 via c-file counterplay.",
            "أعلى فرص فوز للأسود ضد 1.e4 عبر اللعب المضاد على عمود c.",
            "Lags in kingside development if Black plays too many pawn moves.",
            "تأخر في انتشار جناح الملك إذا بالغ الأسود في تحريك البيادق.",
            listOf("Nf3", "Nc3", "c3"), 95400
        ),
        RawOpening(
            "B90", "Sicilian Defense: Najdorf", "الدفاع الصقلي: نايدورف",
            "e4 c5 Nf3 d6 d4 cxd4 Nxd4 Nf6 Nc3 a6",
            "Prevents Nb5/Bb5+ and prepares dynamic queenside expansion with ...b5.",
            "يمنع Nb5/Bb5+ ويمهد لتوسع ديناميكي على جناح الوزير بنقلة ...b5.",
            "Poisoned Pawn (...Qb6) tactical mines in the Bg5 variation.",
            "ألغام البيدق المسموم (...Qb6) التكتيكية في تفريع Bg5.",
            "Fiercely sharp, double-edged counterplay favored by world champions.",
            "لعب مضاد حاد مزدوج الحد يفضله أبطال العالم.",
            "One tactical slip in the English Attack or Bg5 leads to swift defeat.",
            "زلة تكتيكية واحدة في الهجوم الإنجليزي تؤدي لخسارة سريعة.",
            listOf("Be3", "Bg5", "Be2", "Bc4"), 38900
        ),
        RawOpening(
            "B70", "Sicilian Defense: Dragon", "الدفاع الصقلي: التنين",
            "e4 c5 Nf3 d6 d4 cxd4 Nxd4 Nf6 Nc3 g6",
            "Fianchettoes the dark-squared bishop onto the a1-h8 diagonal for fierce pressure.",
            "ينشر فيل المربعات الداكنة على الوتر الطويل a1-h8 بضغط هائل.",
            "Yugoslav Attack (Be3, f3, Qd2, O-O-O) leads to razor-sharp opposite-side castling races.",
            "الهجوم اليوغوسلافي يفتح سباق تبييت متعاكس شديد الخطورة.",
            "Clear thematic sacrifices on c3 and tremendous dark-square control.",
            "تضحيات تكتيكية واضحة على c3 وسيطرة قوية على المربعات الداكنة.",
            "Vulnerable h-file when White pushes h4-h5 quickly.",
            "عمود h مكشوف عندما يدفع الأبيض h4-h5 بسرعة.",
            listOf("Be3", "Be2", "f4"), 19800
        ),
        RawOpening(
            "B12", "Caro-Kann Defense", "دفاع كارو-كان",
            "e4 c6 d4 d5",
            "Supports ...d5 without blocking the light-squared c8 bishop.",
            "يدعم ...d5 دون إغلاق الطريق أمام فيل المربعات الفاتحة c8.",
            "Smothered mate trap after ...Nd7 5.Qe2 Ngf6 6.Nd6#.",
            "فخ الكش مات المخنوق على مربع d6 إذا حبس الأسود ملكه.",
            "Rock-solid pawn structure and strong endgame prospects.",
            "هيكل بيادق متين جدًا وفرص ممتازة في النهايات.",
            "Less space in the Advance Variation (3.e5) requires careful timing of ...c5.",
            "مساحة أقل في تفريع التقدم تتطلب توقيتًا دقيقًا لنقلة ...c5.",
            listOf("Nc3", "e5", "exd5"), 34100
        ),
        RawOpening(
            "C00", "French Defense", "الدفاع الفرنسي",
            "e4 e6 d4 d5",
            "Challenges White's center immediately while keeping the e6-d5 chain intact.",
            "يتحدى مركز الأبيض فورًا مع الحفاظ على سلسلة البيادق e6-d5.",
            "Greek Gift sacrifice (Bxh7+) threatens whenever Black castles into a poorly defended kingside.",
            "تضحية الهدية اليونانية (Bxh7+) تهدد جناح الملك إذا غفل الأسود عن الدفاع.",
            "Strong counterattacks on the c-file and against White's d4 base.",
            "هجمات مضادة قوية على عمود c وضد قاعدة d4.",
            "The c8 bishop can remain passive behind the e6 pawn.",
            "قد يظل فيل c8 محصورًا خلف بيدق e6.",
            listOf("Nc3", "Nd2", "e5", "exd5"), 41200
        ),
        RawOpening(
            "C42", "Petrov's Defense", "دفاع بتروف",
            "e4 e5 Nf3 Nf6",
            "Symmetrical counterattack on e4 avoiding Ruy Lopez & Italian sidelines.",
            "هجوم مضاد متماثل على بيدق e4 لتجنب ضغوط روي لوبيز والإيطالي.",
            "3.Nxe5 Nxe4? 4.Qe2 loses material or forces awkward retreats.",
            "نقلة 3...Nxe4? تسمح بـ 4.Qe2 التي تربح مادة أو تجبر الحصان على التراجع.",
            "Very reliable and difficult for White to crack without sharp gambits.",
            "موثوق للغاية ويصعب على الأبيض اختراقه.",
            "Lower winning chances if Black aims purely for symmetry.",
            "فرص فوز أقل للأسود إذا اكتفى بالتناظر.",
            listOf("Nxe5", "d4", "Nc3"), 21500
        ),
        RawOpening(
            "C45", "Scotch Game", "اللعبة الأسكتلندية",
            "e4 e5 Nf3 Nc6 d4 exd4 Nxd4",
            "Opens the center early to seize space and free piece play.",
            "يفتح المركز مبكرًا لانتزاع المساحة وتنشيط القطع.",
            "4...Bc5 5.Nxc6 Qf6 forces immediate precision on f2.",
            "الخطوط الحادة مثل ...Bc5 و ...Qh4 تتطلب حسابًا دقيقًا.",
            "Direct, active piece play with minimal quiet maneuvering.",
            "لعب مباشر ونشط للقطع دون مناورات بطيئة.",
            "White commits central tension early, giving Black clear targets.",
            "يُنهي الأبيض التوتر المركزي مبكرًا مما يوضح أهداف الأسود.",
            listOf("Bc5", "Nf6", "Qh4"), 18700
        ),
        RawOpening(
            "C25", "Vienna Game", "افتتاح فيينا",
            "e4 e5 Nc3",
            "Reinforces e4 while keeping the f2-f4 pawn break open.",
            "يعزز بيدق e4 مع إبقاء خيار دفع f2-f4 مفتوحًا.",
            "Vienna Gambit (f4) punishes ...exf4 with rapid central control.",
            "جامبيت فيينا (f4) يعاقب على أخذ البيدق بسيطرة مركزية سريعة.",
            "Flexible setups catching unprepared e5 players off guard.",
            "تشكيلات مرنة تفاجئ لاعبي 1...e5 غير المستعدين.",
            "2...Nf6 3.f4 d5 equalizes comfortably if Black knows theory.",
            "تعادل مريح للأسود عبر 2...Nf6 3.f4 d5 عند معرفة النظرية.",
            listOf("Nf6", "Nc6", "Bc5"), 12400
        ),
        RawOpening(
            "D06", "Queen's Gambit", "جامبيت الوزير",
            "d4 d5 c4",
            "Offers a wing pawn to deflect Black's central d5 pawn and control e4.",
            "يعرض بيدقًا جناحيًا لإبعاد بيدق d5 المركزي والسيطرة على e4.",
            "Attempting to hold the c4 pawn with ...b5 often collapses after a4-axb5 and Qf3.",
            "محاولة التمسك ببيدق c4 بنقلة ...b5 تنهار بعد a4 و Qf3.",
            "Foundational strategic opening with deep central control.",
            "افتتاح استراتيجي كلاسيكي يمنح سيطرة مركزية عميقة.",
            "Requires patience against solid defenses like the Slav and QGD.",
            "يتطلب صبرًا ضد الدفاعات المتينة مثل السلافي والمرفوض.",
            listOf("e6", "c6", "dxc4", "Nf6"), 58900
        ),
        RawOpening(
            "D30", "Queen's Gambit Declined", "جامبيت الوزير المرفوض",
            "d4 d5 c4 e6",
            "Maintains the d5 stronghold solidly while preparing ...Nf6 and ...Be7.",
            "يحافظ على حصن d5 بصلابة مع التحضير لـ ...Nf6 و ...Be7.",
            "Elephant Trap (Nxd5? Nxd5 Bxd8 Bb4+) wins White's queen if White grabs d5 prematurely.",
            "فخ الفيل الشهير يربح وزير الأبيض إذا أخذ بيدق d5 قبل الأوان.",
            "Timeless, resilient defense trusted at every level up to World Championships.",
            "دفاع صلب وخالد يعتمد عليه أبطال العالم.",
            "Black must solve the freeing break (...c5 or ...e5) for the c8 bishop.",
            "يجب على الأسود تحرير فيل c8 عبر كسر ...c5 أو ...e5.",
            listOf("Nc3", "Nf3", "cxd5"), 36200
        ),
        RawOpening(
            "D10", "Slav Defense", "الدفاع السلافي",
            "d4 d5 c4 c6",
            "Supports d5 with a pawn while keeping the c8-h3 diagonal open for the bishop.",
            "يدعم d5 ببيدق c6 مع إبقاء الوتر مفتوحًا لفيل المربعات الفاتحة c8.",
            "Early ...Bf5 can walk into Qb3 pressure on b7 and d5.",
            "إخراج الفيل ...Bf5 مبكرًا يتعرض لضغط Qb3 على b7 و d5.",
            "Solid pawn structure with dynamic ...dxc4 and ...b5 counterplay.",
            "هيكل متين مع إمكانية اللعب المضاد بـ ...dxc4 و ...b5.",
            "Semi-Slav lines become tactically extreme.",
            "تفريعات شبه السلافي تصبح معقدة تكتيكيًا للغاية.",
            listOf("Nf3", "Nc3", "cxd5"), 28600
        ),
        RawOpening(
            "D02", "London System", "نظام لندن",
            "d4 d5 Bf4",
            "Builds a dependable pyramid structure (d4, e3, c3) with safe piece harmony.",
            "يبني هرم بيادق متماسكًا (d4, e3, c3) مع تناغم آمن للقطع.",
            "Greek Gift & Ne5 kingside attacks if Black castles carelessly.",
            "هجمات Ne5 والهدية اليونانية إذا لم ينتبه الأسود لأمان الملك.",
            "Easy to learn, low memorization, solid against almost any Black setup.",
            "سهل التعلم، قليل الحفظ، ومتماسك ضد أغلب ردود الأسود.",
            "Seldom challenges Black in the opening if Black plays ...c5 early.",
            "نادرًا ما يضع الأسود تحت ضغط مبكر إذا لعب ...c5 بسرعة.",
            listOf("Nf6", "c5", "e6"), 31500
        ),
        RawOpening(
            "E60", "King's Indian Defense", "الدفاع الهندي للملك",
            "d4 Nf6 c4 g6 Nc3 Bg7",
            "Allows White a broad pawn center to later counterattack it with ...e5 or ...c5.",
            "يسمح للأبيض بمركز واسع ليهاجمه لاحقًا عبر ...e5 أو ...c5 مع هجوم ملكي.",
            "Mar del Plata attack launches devastating kingside pawn storms with ...f5-f4-g5.",
            "هجوم مار ديل بلاتا يطلق عاصفة بيادق مدمرة على جناح الملك.",
            "Dynamic, uncompromising counterattacking weapon for Black.",
            "سلاح هجومي مضاد حاد يبحث عن الفوز بالأسود.",
            "Space disadvantage if White locks the queenside and attacks first.",
            "ضيق المساحة إذا سبق الأبيض بالهجوم على جناح الوزير.",
            listOf("e4", "Nf3", "g3"), 33700
        ),
        RawOpening(
            "E20", "Nimzo-Indian Defense", "دفاع نيمزو-إنديان",
            "d4 Nf6 c4 e6 Nc3 Bb4",
            "Pins the c3 knight to fight for control of e4 and damage White's queenside pawns.",
            "يثبت حصان c3 للقتال على مربع e4 وإضعاف بيادق جناح الوزير.",
            "4.Qc2 and 4.e3 battle for the bishop pair vs superior dark-square control.",
            "معركة استراتيجية بين زوج الفيلة والسيطرة على المربعات الداكنة.",
            "Considered one of the soundest and richest defenses to 1.d4.",
            "يُعد من أمتن وأغنى الدفاعات ضد 1.d4 على الإطلاق.",
            "Black often parts with the dark-squared bishop early.",
            "غالبًا ما يتنازل الأسود عن فيل المربعات الداكنة مبكرًا.",
            listOf("e3", "Qc2", "Nf3", "a3"), 27900
        ),
        RawOpening(
            "E00", "Catalan Opening", "الافتتاح الكتالوني",
            "d4 Nf6 c4 e6 g3",
            "Combines Queen's Gambit central pressure with a powerful kingside fianchetto on g2.",
            "يجمع بين ضغط جامبيت الوزير وفيل قوي على الوتر الطويل g2.",
            "Long-diagonal pressure against b7 paralyzes Black's queenside development.",
            "الضغط المستمر على الوتر الطويل يعيق انتشار جناح الوزير للأسود.",
            "Nagging positional edge that persists deep into the endgame.",
            "أفضلية استراتيجية طويلة الأمد تستمر حتى النهاية.",
            "White must know how to handle the Open Catalan (...dxc4) pawn sacrifices.",
            "يتطلب معرفة دقيقة بتضحيات البيدق في الكتالوني المفتوح.",
            listOf("d5", "Bb4+", "c5"), 22100
        ),
        RawOpening(
            "A10", "English Opening", "الافتتاح الإنجليزي",
            "c4",
            "Controls d5 from the flank and transposes flexibly into reversed Sicilian or d4 setups.",
            "يسيطر على مربع d5 من الجناح ويتحول بمرونة إلى صقلي معكوس أو تشكيلات d4.",
            "Botvinnik System sets up a crushing f4-e4-d3 clamp.",
            "نظام بوتفنيك يؤسس قبضة قوية عبر f4-e4-d3.",
            "Highly flexible, rewards deep strategic understanding over rote memorization.",
            "مرن جدًا ويكافئ الفهم الاستراتيجي العميق.",
            "Less immediate central forcing lines if Black replies 1...e5 or 1...c5.",
            "تحدٍ أقل حدة للمركز إذا رد الأسود بـ 1...e5.",
            listOf("e5", "Nf6", "c5", "e6"), 29800
        ),
        RawOpening(
            "B01", "Scandinavian Defense", "الدفاع الإسكندنافي",
            "e4 d5 exd5 Qxd5",
            "Immediately breaks White's e4 pawn and sets up solid light-square structure.",
            "يكسر بيدق e4 فورًا ويؤسس هيكلًا متماسكًا مع إخراج الوزير أو 2...Nf6.",
            "3.Nc3 Qa5 4.d4 Nf6 5.Nf3 Bg4 keeps active piece play.",
            "3.Nc3 Qa5 تحافظ على ضغط نشط وتجنب الوقوع في فخاخ المطاردة.",
            "Direct, clear pawn structure with few surprise sidelines.",
            "هيكل واضح ومباشر وقليل المفاجآت.",
            "White gains early tempos chasing the queen if Black isn't careful.",
            "يكسب الأبيض إيقاعات سريعة بمطاردة الوزير إن لم يحذر الأسود.",
            listOf("Nc3", "Nf3", "d4"), 16900
        ),
        RawOpening(
            "B02", "Alekhine's Defense", "دفاع أليخين",
            "e4 Nf6",
            "Provokes White's pawns forward to attack an overextended center later.",
            "يستفز بيادق الأبيض للتقدم ثم يهاجم المركز الممتد لاحقًا.",
            "Four Pawns Attack (e4-d4-c4-f4) turns tactical rapidly.",
            "هجوم البيادق الأربعة يخلق صراعًا تكتيكيًا حادًا.",
            "Unbalanced, provocative defense for creative players.",
            "دفاع غير متماثل ومبتكر للاعبين الهجوميين.",
            "White retains a strong space edge with accurate central play.",
            "يحتفظ الأبيض بأفضلية مساحة واضحة مع اللعب الدقيق.",
            listOf("e5", "Nc3"), 8400
        ),
        RawOpening(
            "A45", "Trompowsky Attack", "هجوم ترومبوفسكي",
            "d4 Nf6 Bg5",
            "Pins or exchanges the f6 knight immediately, bypassing Indian theory.",
            "يهاجم حصان f6 فورًا لتجنب الخطوط الهندية المعتادة.",
            "2...Ne4 3.Bf4 c5 leads to sharp imbalanced play.",
            "2...Ne4 3.Bf4 c5 تقود إلى مواقف حادة غير متوازنة.",
            "Sidesteps massive d4 theory and creates fresh positions early.",
            "يتجنب حفظ النظرية الطويلة ويخلق مواقف حيوية مبكرًا.",
            "Gives up the bishop pair if White takes on f6 willingly.",
            "يتخلى عن زوج الفيلة إذا بدل على f6 طوعًا.",
            listOf("Ne4", "e6", "d5", "c5"), 11200
        ),
        RawOpening(
            "D85", "Grunfeld Defense", "دفاع غرونفيلد",
            "d4 Nf6 c4 g6 Nc3 d5",
            "Sacrifices the center temporarily to bombard d4 with ...Bg7, ...c5, and ...Nc6.",
            "يسلم المركز مؤقتًا ليقصف مربع d4 عبر ...Bg7 و ...c5 و ...Nc6.",
            "Exchange Variation (cxd5 Nxd5 e4 Nxc3 bxc3 Bg7) creates explosive central battles.",
            "تفريع التبديل يولد معركة نارية حول مركز الأبيض الضخم.",
            "Dynamic counterplay and active pieces from move 5.",
            "لعب مضاد ديناميكي وقطع نشطة منذ النقلة الخامسة.",
            "White's protected passed d-pawn can decide the endgame.",
            "بيدق d السالك المحمي قد يحسم النهاية لصالح الأبيض.",
            listOf("cxd5", "Nf3", "Bf4"), 19100
        ),
        RawOpening(
            "A80", "Dutch Defense", "الدفاع الهولندي",
            "d4 f5",
            "Seizes control of e4 asymmetrically and prepares kingside attacking play.",
            "يسيطر على مربع e4 بشكل غير متماثل ويحضر لهجوم على جناح الملك.",
            "Staunton Gambit (2.e4!) punishes weakened e8-h5 diagonals.",
            "جامبيت ستونتون (2.e4) يستغل ضعف الوتر الملكي.",
            "Fighting choice with distinct Leningrad and Stonewall structures.",
            "خيار قتالي بتشكيلات لينينغراد والجدار الحجري.",
            "Weakens the dark squares around Black's king early.",
            "يُضعف المربعات الداكنة حول الملك الأسود مبكرًا.",
            listOf("c4", "g3", "Nf3", "Bg5"), 10300
        )
    )

    val entries: List<OpeningEntry> by lazy {
        RAW_ENTRIES.map { raw ->
            var pos = ChessPosition.standardStart()
            val sanList = mutableListOf<String>()
            for (tok in raw.line.split(" ")) {
                val m = SanCodec.parseSan(pos, tok) ?: break
                sanList.add(SanCodec.toSan(pos, m))
                pos = pos.applyMove(m)
            }
            OpeningEntry(
                eco = raw.eco,
                nameEn = raw.nameEn,
                nameAr = raw.nameAr,
                movesSan = sanList,
                ideaEn = raw.ideaEn,
                ideaAr = raw.ideaAr,
                trapEn = raw.trapEn,
                trapAr = raw.trapAr,
                strengthsEn = raw.strengthsEn,
                strengthsAr = raw.strengthsAr,
                weaknessesEn = raw.weaknessesEn,
                weaknessesAr = raw.weaknessesAr,
                popularContinuations = raw.continuations,
                masterGamesCount = raw.masterCount,
                finalFen = FenCodec.serialize(pos)
            )
        }
    }

    // Index of Zobrist hashes -> next book moves and opening name
    private val bookTree: Map<Long, Pair<OpeningEntry?, List<Move>>> by lazy {
        val map = HashMap<Long, Pair<OpeningEntry?, MutableList<Move>>>()
        val entryByHash = HashMap<Long, OpeningEntry>()

        for (entry in entries) {
            var pos = ChessPosition.standardStart()
            for (san in entry.movesSan) {
                val m = SanCodec.parseSan(pos, san) ?: break
                val bucket = map.getOrPut(pos.zobristHash) { null to mutableListOf() }
                if (m !in bucket.second) bucket.second.add(m)
                pos = pos.applyMove(m)
            }
            entryByHash[pos.zobristHash] = entry
        }

        val combined = HashMap<Long, Pair<OpeningEntry?, List<Move>>>()
        for ((hash, pair) in map) {
            combined[hash] = entryByHash[hash] to pair.second
        }
        for ((hash, entry) in entryByHash) {
            if (!combined.containsKey(hash)) {
                combined[hash] = entry to emptyList()
            }
        }
        combined
    }

    fun isBookPosition(position: ChessPosition): Boolean {
        return bookTree.containsKey(position.zobristHash)
    }

    fun getBookMoves(position: ChessPosition): List<Move> {
        return bookTree[position.zobristHash]?.second ?: emptyList()
    }

    fun identifyOpening(positionHistory: List<ChessPosition>): OpeningEntry? {
        for (i in positionHistory.lastIndex downTo 0) {
            val hash = positionHistory[i].zobristHash
            bookTree[hash]?.first?.let { return it }
            entries.firstOrNull { FenCodec.parse(it.finalFen).zobristHash == hash }?.let { return it }
        }
        return null
    }

    fun findOpeningForBoard(position: ChessPosition): OpeningEntry? {
        bookTree[position.zobristHash]?.first?.let { return it }
        return entries.firstOrNull { FenCodec.parse(it.finalFen).zobristHash == position.zobristHash }
    }
}
