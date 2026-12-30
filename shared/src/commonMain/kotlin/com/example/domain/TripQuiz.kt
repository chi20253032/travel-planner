package com.example.domain

import com.example.data.models.TimelineItem
import kotlin.random.Random

/** One question; [right] is where the right answer stands among [options]. */
data class QuizCard(val question: String, val options: List<String>, val right: Int, val why: String = "")

/** Questions for the ride: five subjects, and one made of the family's own trip. */
object TripQuiz {
    enum class Subject(val glyph: String, val ja: String, val en: String) {
        RIDES("travel_train", "乗り物", "Trains, planes and ships"),
        JAPAN("travel_mount", "日本の地理", "Geography of Japan"),
        FOOD("food_bento", "食べ物", "Food"),
        NATURE("moon_full", "自然と生きもの", "Nature and animals"),
        SAFETY("shield", "旅の安全", "Safe on the way")
    }

    /** Subject, then question, right answer, two wrong ones and the reason, in Japanese and in English. The right one is always first here. */
    private val BANK = """
RIDES|日本で最初の新幹線が走り始めたのは何年？|1964年|1954年|1974年|東京と新大阪の間で、東京オリンピックの年に開業しました|In which year did the first Shinkansen start running?|1964|1954|1974|It opened between Tokyo and Shin-Osaka in the year of the Tokyo Olympics
RIDES|東海道新幹線で、止まる駅がいちばん少ない列車は？|のぞみ|ひかり|こだま|こだまは全部の駅に止まります|Which Tokaido Shinkansen train stops the least?|Nozomi|Hikari|Kodama|Kodama stops at every station
RIDES|新幹線の線路の幅は、JRのほとんどの在来線と比べると？|広い|同じ|せまい|新幹線は1,435mm、在来線の多くは1,067mmです|How wide are Shinkansen tracks next to most other JR lines?|Wider|The same|Narrower|1,435 mm against 1,067 mm
RIDES|日本でいちばん長い鉄道トンネルは？|青函トンネル|関門トンネル|丹那トンネル|本州と北海道をつなぎ、長さは約54kmです|Which is the longest railway tunnel in Japan?|Seikan Tunnel|Kanmon Tunnel|Tanna Tunnel|It joins Honshu and Hokkaido and is about 54 km long
RIDES|飛行機の左のつばさの先にある明かりは何色？|赤|緑|青|左が赤、右が緑です。夜でも飛ぶ向きが分かります|What colour is the light on the tip of a plane's left wing?|Red|Green|Blue|Left is red and right is green, so the direction shows at night
RIDES|船で「スターボード」と呼ぶのはどちら側？|右|左|うしろ|左側は「ポート」と呼びます|Which side of a ship is "starboard"?|The right|The left|The back|The left side is called "port"
RIDES|黄色い新幹線「ドクターイエロー」の仕事は？|線路や電線を調べる|荷物を運ぶ|雪をとかす|走りながら、線路や電線におかしい所がないかを調べます|What is the yellow Shinkansen "Doctor Yellow" for?|Checking tracks and wires|Carrying parcels|Melting snow|It looks for faults in tracks and wires while it runs
RIDES|電車の運転士が、指をさして声を出すのはなぜ？|まちがいを防ぐため|お客さんへのあいさつ|体をあたためるため|目と指と声で確かめると、見落としが減ります|Why do train drivers point and call out?|To avoid mistakes|To greet passengers|To keep warm|Checking with eyes, finger and voice means less is missed
JAPAN|富士山の高さは？|3,776m|2,776m|4,776m|「みななろう」と覚える人もいます|How high is Mount Fuji?|3,776 m|2,776 m|4,776 m|It is the highest mountain in Japan
JAPAN|日本でいちばん大きい湖は？|琵琶湖|霞ヶ浦|浜名湖|滋賀県にあります|Which is the largest lake in Japan?|Lake Biwa|Lake Kasumigaura|Lake Hamana|It lies in Shiga
JAPAN|日本でいちばん長い川は？|信濃川|利根川|石狩川|長さは367km。長野県では千曲川と呼ばれます|Which is the longest river in Japan?|Shinano|Tone|Ishikari|It is 367 km long
JAPAN|都道府県は全部でいくつ？|47|45|50|1都1道2府43県です|How many prefectures does Japan have?|47|45|50|One "to", one "do", two "fu" and 43 "ken"
JAPAN|いちばん面積の小さい都道府県は？|香川県|大阪府|東京都|大阪府は2番目に小さい所です|Which prefecture has the smallest area?|Kagawa|Osaka|Tokyo|Osaka is the second smallest
JAPAN|海に面していない県は？|長野県|三重県|福井県|海のない県は、ほかに7つあります|Which of these has no sea?|Nagano|Mie|Fukui|There are seven more without a coast
JAPAN|横浜市がある県は？|神奈川県|千葉県|埼玉県|市の中では、日本でいちばん人口の多い市です|In which prefecture is Yokohama?|Kanagawa|Chiba|Saitama|It has more people than any other city in Japan
JAPAN|海の中に大きな鳥居が立つ厳島神社があるのは？|広島県|京都府|福岡県|宮島という島にあります|Where is Itsukushima Shrine with its gate in the sea?|Hiroshima|Kyoto|Fukuoka|It stands on the island of Miyajima
FOOD|とうふは何から作る？|大豆|お米|じゃがいも|しょうゆ、みそ、納豆も大豆から作ります|What is tofu made of?|Soybeans|Rice|Potatoes|Soy sauce, miso and natto are made of them too
FOOD|うどんは何の粉から作る？|小麦|そばの実|お米|塩と水を入れて、よくこねます|Which flour are udon noodles made of?|Wheat|Buckwheat|Rice|It is kneaded well with salt and water
FOOD|「讃岐うどん」で有名な県は？|香川県|愛媛県|秋田県|讃岐は香川県の昔の名前です|Which prefecture is known for Sanuki udon?|Kagawa|Ehime|Akita|Sanuki is its old name
FOOD|「いくら」は何の魚の卵？|サケ|タラ|マグロ|タラの卵は「たらこ」です|Which fish lays the eggs called ikura?|Salmon|Cod|Tuna|Eggs of cod are called tarako
FOOD|かまぼこのおもな材料は？|白身の魚|とり肉|大豆|魚のすり身を蒸したり焼いたりして作ります|What is kamaboko mainly made of?|White fish|Chicken|Soybeans|Minced fish is steamed or grilled
FOOD|おにぎりに巻く「のり」は何からできている？|海藻|木の葉|お米|海でとれた海藻を、紙のようにうすく干したものです|What is the nori around a rice ball?|Seaweed|Leaves of a tree|Rice|Seaweed is dried as thin as paper
FOOD|抹茶は何を粉にしたもの？|お茶の葉|よもぎ|ほうれん草|緑茶も紅茶も、同じ木の葉から作ります|What is ground into matcha?|Tea leaves|Mugwort|Spinach|Green and black tea come from the same plant
FOOD|もんじゃ焼きの店が並ぶことで有名な東京の町は？|月島|浅草橋|渋谷|「もんじゃストリート」と呼ばれる通りがあります|Which part of Tokyo is known for its monjayaki street?|Tsukishima|Asakusabashi|Shibuya|The street is called "Monja Street"
NATURE|タコの心臓はいくつある？|3つ|1つ|2つ|体に送る心臓が1つ、えらに送る心臓が2つあります|How many hearts does an octopus have?|Three|One|Two|One for the body and two for the gills
NATURE|キリンの首の骨の数は？|人と同じ7個|14個|30個|1個ずつがとても長いのです|How many bones are in a giraffe's neck?|Seven, like ours|14|30|Each of them is very long
NATURE|クジラは何のなかま？|ほ乳類|魚類|は虫類|おっぱいで子どもを育て、息をしに海の上へ出てきます|What kind of animal is a whale?|A mammal|A fish|A reptile|It feeds its young with milk and comes up to breathe
NATURE|セミの幼虫はどこでくらしている？|土の中|水の中|木の葉の上|木の根の汁を吸って、何年もすごします|Where do young cicadas live?|In the ground|In water|On leaves|They drink from roots for years
NATURE|ジャイアントパンダがおもに食べるものは？|竹|魚|木の実|1日に10kg以上食べることもあります|What do giant pandas mostly eat?|Bamboo|Fish|Nuts|Often more than 10 kg a day
NATURE|雷が光ってから3秒で音がした。雷までのきょりは？|約1km|約100m|約10km|音は1秒に約340m進みます。聞こえたら建物の中へ|Thunder comes 3 seconds after the flash. How far is it?|About 1 km|About 100 m|About 10 km|Sound goes about 340 m a second. Go indoors when you hear it
NATURE|月が地球のまわりを1周するのにかかるのは？|約1か月|約1日|約1年|約27日で1周します|How long does the moon take around the earth?|About a month|About a day|About a year|It takes about 27 days
NATURE|太陽がのぼるのはどちらから？|東|西|北|のぼる方を向くと、右手が南です|Where does the sun rise?|In the east|In the west|In the north|Facing it, the south is on your right
SAFETY|子どもが夜に急に具合が悪くなった。相談できる番号は？|#8000|#9110|177|子ども医療電話相談です。迷うときに聞けます。急ぐときは119|Your child falls ill at night in Japan. Whom can you ask?|#8000|#9110|177|The children's medical line. When it is urgent, call 119
SAFETY|救急車を呼ぶ番号は？|119|110|118|火事のときも119です|Which number calls an ambulance in Japan?|119|110|118|It is 119 for a fire too
SAFETY|海で事故を見たときにかける番号は？|118|177|171|海上保安庁につながります|You see an accident at sea in Japan. Which number?|118|177|171|It reaches the coast guard
SAFETY|大きな災害で電話がつながらない。声の伝言を残せる番号は？|171|117|104|災害用伝言ダイヤルです。家族で使い方を決めておくと安心です|Phones are jammed after a disaster in Japan. Where can you leave a voice message?|171|117|104|Agree in the family beforehand on how to use it
SAFETY|車でシートベルトをするのは？|全部の席|運転席だけ|前の席だけ|うしろの席でも、つけるきまりです|Where in a car is a seat belt required?|On every seat|Only for the driver|Only in front|In the back as well
SAFETY|暑い日の水分のとり方でよいのは？|のどがかわく前に少しずつ|のどがかわいてから一気に|食事のときだけ|出かける前と、遊んでいる間もこまめに飲みます|How should you drink on a hot day?|Little by little, before you are thirsty|A lot once you are thirsty|Only at meals|Before you go out and while you play
SAFETY|家族とはぐれたら、まずどうする？|動き回らず、お店や駅の人に言う|1人で遠くまでさがす|知らない人の車に乗る|集合場所を先に決めておくと、もっと安心です|You lost your family. What first?|Stay near and tell the staff|Search far away alone|Get into a stranger's car|It helps to agree on a meeting place beforehand
SAFETY|駅のホームで物を線路に落とした。どうする？|駅の人に言う|自分でおりて取る|長いかさで取る|電車がすぐに来ることがあります。線路には絶対におりません|You dropped something on the tracks. What now?|Tell the staff|Climb down for it|Reach with an umbrella|A train may come at once. Never go down
"""

    private val cards: List<Triple<Subject, QuizCard, QuizCard>> = BANK.trim().lines().map { line ->
        val f = line.split('|')
        Triple(Subject.valueOf(f[0]), QuizCard(f[1], f.subList(2, 5), 0, f[5]), QuizCard(f[6], f.subList(7, 10), 0, f[10]))
    }

    /** Every question of [subject], both the order and the answers mixed. */
    fun of(subject: Subject, japanese: Boolean, random: Random = Random): List<QuizCard> =
        cards.filter { it.first == subject }.map { if (japanese) it.second else it.third }.shuffled(random).map { mixed(it, random) }

    fun mixed(card: QuizCard, random: Random = Random): QuizCard {
        val answer = card.options[card.right]
        val options = card.options.shuffled(random)
        return card.copy(options = options, right = options.indexOf(answer))
    }

    /** Up to eight questions about the trip itself, or none where there is too little to ask. */
    fun ofTrip(timeline: List<TimelineItem>, japanese: Boolean, random: Random = Random): List<QuizCard> {
        val stops = TripAnalyticsEngine.sortTimelineForDisplay(timeline).filter { it.activity.isNotBlank() }
        // A name that comes twice has two right answers.
        val once = stops.groupBy { it.activity.trim() }.filterValues { it.size == 1 }.keys
        val names = once.toList()
        if (names.size < 4) return emptyList()
        fun ask(question: String, answer: String, why: String): QuizCard =
            mixed(QuizCard(question, listOf(answer) + (names - answer).shuffled(random).take(2), 0, why), random)
        val out = ArrayList<QuizCard>()
        val days = stops.map { it.day }.distinct()
        stops.zipWithNext().filter { (a, b) -> a.day == b.day && a.activity.trim() in once && b.activity.trim() in once }.forEach { (a, b) ->
            val (from, to) = a.activity.trim() to b.activity.trim()
            val question = if (japanese) "「$from」の次に行くのは？" else "What comes after \"$from\"?"
            val others = (names - from - to).shuffled(random).take(2)
            out += mixed(QuizCard(question, listOf(to) + others, 0, if (japanese) "${b.day}日目の ${b.time} です" else "Day ${b.day}, ${b.time}"), random)
        }
        days.forEach { day ->
            val first = stops.first { it.day == day }
            val name = first.activity.trim()
            if (name in once) {
                out += ask(if (japanese) "${day}日目の最初の予定は？" else "What is first on day $day?", name, if (japanese) "${first.time} からです" else "It starts at ${first.time}")
            }
        }
        if (days.size >= 2) stops.filter { it.activity.trim() in once }.forEach { stop ->
            val all = (1..maxOf(3, days.max())).toList()
            val answer = if (japanese) "${stop.day}日目" else "Day ${stop.day}"
            val others = (all - stop.day).shuffled(random).take(2).map { if (japanese) "${it}日目" else "Day $it" }
            val name = stop.activity.trim()
            out += mixed(QuizCard(if (japanese) "「$name」は何日目？" else "On which day is \"$name\"?", listOf(answer) + others, 0, stop.time), random)
        }
        return out.distinctBy { it.question }.shuffled(random).take(8)
    }
}
