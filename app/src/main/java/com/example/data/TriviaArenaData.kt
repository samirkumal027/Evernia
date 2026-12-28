package com.example.data

data class QuizArenaItem(
    val id: String,
    val category: String,
    val question: String,
    val options: List<String>,
    val answerIndex: Int,
    val explanation: String,
)

data class RiddleItem(
    val id: String,
    val category: String,
    val riddle: String,
    val hint: String,
    val answer: String,
)

object TriviaArenaData {

    val categories = listOf(
        "All",
        "Nepal & Heritage",
        "Science & Space",
        "Math & Logic",
        "World & Geography",
        "Tech & Coding",
    )

    val questions: List<QuizArenaItem> = listOf(
        // ==================== NEPAL & HERITAGE (10) ====================
        QuizArenaItem("np_1", "Nepal & Heritage", "Which ancient pillar inscription in Nepal was erected by King Manadeva I in 464 CE?", listOf("Lumbini Pillar", "Changu Narayan Pillar", "Swayambhu Slab", "Janakpur Stele"), 1, "King Manadeva I placed the Changu Narayan pillar inscription during the Licchavi era."),
        QuizArenaItem("np_2", "Nepal & Heritage", "Which five-tiered pagoda temple stands in Taumadhi Square, Bhaktapur?", listOf("Pashupatinath", "Nyatapola Temple", "Taleju Temple", "Krishna Mandir"), 1, "Built in 1702 CE by King Bhupatindra Malla, Nyatapola is Nepal's tallest pagoda temple."),
        QuizArenaItem("np_3", "Nepal & Heritage", "Which stone temple in Patan Durbar Square was built by King Siddhinarsingh Malla?", listOf("Krishna Mandir", "Kasthamandap", "Muktinath", "Manakamana"), 0, "Krishna Mandir is crafted in Shikhara style from carved stone with 21 pinnacles."),
        QuizArenaItem("np_4", "Nepal & Heritage", "What is the official height of Mount Everest (Sagarmatha) confirmed in 2020?", listOf("8,844.43 m", "8,848.86 m", "8,850.00 m", "8,840.20 m"), 1, "Nepal and China jointly announced the updated height as 8,848.86 meters."),
        QuizArenaItem("np_5", "Nepal & Heritage", "Which river is known as the deepest canyon-carving river passing through Kali Gandaki Gorge?", listOf("Koshi", "Kali Gandaki", "Karnali", "Bagmati"), 1, "The Kali Gandaki Gorge runs between Dhaulagiri and Annapurna, making it one of Earth's deepest gorges."),
        QuizArenaItem("np_6", "Nepal & Heritage", "Which national park in Nepal is home to the endangered one-horned rhinoceros?", listOf("Sagarmatha NP", "Chitwan National Park", "Rara National Park", "Langtang NP"), 1, "Chitwan National Park was Nepal's first national park (1973) and a UNESCO World Heritage Site."),
        QuizArenaItem("np_7", "Nepal & Heritage", "Which is the largest lake by surface area in Nepal?", listOf("Phewa Lake", "Rara Lake", "Tilicho Lake", "Shey Phoksundo"), 1, "Rara Lake in Mugu district covers roughly 10.8 square kilometers at 2,990 m altitude."),
        QuizArenaItem("np_8", "Nepal & Heritage", "Which script was historically used in Nepal Mandala inscriptions and classical manuscripts?", listOf("Ranjana", "Cyrillic", "Hangul", "Hiragana"), 0, "Ranjana script is an ornate calligraphic script originating in Nepal Mandala."),
        QuizArenaItem("np_9", "Nepal & Heritage", "Which historical palace did King Prithvi Narayan Shah capture to unify Kathmandu Valley in 1768?", listOf("Kathmandu Durbar", "Gorkha Durbar", "Palpa Durbar", "Nuwakot Fort"), 0, "Kathmandu fell during the Indra Jatra festival in September 1768."),
        QuizArenaItem("np_10", "Nepal & Heritage", "Which lake in Manang is famous for being one of the world's highest trekkable lakes?", listOf("Begnas Lake", "Tilicho Lake", "Gosaikunda", "Tsho Rolpa"), 1, "Tilicho Lake sits at an elevation of around 4,919 meters in the Annapurna range."),

        // ==================== SCIENCE & SPACE (10) ====================
        QuizArenaItem("sc_1", "Science & Space", "What is the chemical symbol for the element Gold?", listOf("Gd", "Go", "Au", "Ag"), 2, "Au comes from the Latin 'aurum', meaning shining dawn."),
        QuizArenaItem("sc_2", "Science & Space", "Which planet in our solar system rotates on its side at nearly a 98° tilt?", listOf("Saturn", "Uranus", "Neptune", "Venus"), 1, "Uranus has an extreme axial tilt, causing decades-long polar seasons."),
        QuizArenaItem("sc_3", "Science & Space", "Which organelle is known as the powerhouse of the eukaryotic cell?", listOf("Ribosome", "Mitochondrion", "Golgi apparatus", "Lysosome"), 1, "Mitochondria generate most of the cell's ATP chemical energy."),
        QuizArenaItem("sc_4", "Science & Space", "Approximately how fast does light travel in a vacuum?", listOf("300,000 km/s", "150,000 km/s", "30,000 km/s", "3,000 km/s"), 0, "Exact speed of light is 299,792,458 meters per second."),
        QuizArenaItem("sc_5", "Science & Space", "Which gas makes up roughly 78% of Earth's dry atmosphere?", listOf("Oxygen", "Nitrogen", "Carbon Dioxide", "Argon"), 1, "Nitrogen accounts for ~78%, oxygen ~21%, and argon ~0.93%."),
        QuizArenaItem("sc_6", "Science & Space", "What is the SI unit of electrical resistance?", listOf("Watt", "Ohm", "Volt", "Ampere"), 1, "Named after Georg Ohm; 1 Ohm = 1 Volt / 1 Ampere."),
        QuizArenaItem("sc_7", "Science & Space", "Which vitamin is synthesized by human skin when exposed to UVB sunlight?", listOf("Vitamin A", "Vitamin C", "Vitamin D", "Vitamin K"), 2, "UVB converts a precursor in skin into active Vitamin D."),
        QuizArenaItem("sc_8", "Science & Space", "Which moon of Saturn has a thick nitrogen atmosphere and liquid methane lakes?", listOf("Europa", "Titan", "Enceladus", "Ganymede"), 1, "Titan is the only moon in the solar system known to have a dense atmosphere."),
        QuizArenaItem("sc_9", "Science & Space", "What phenomenon causes the sky to look blue during a clear afternoon?", listOf("Refraction", "Rayleigh scattering", "Diffraction", "Polarization"), 1, "Shorter blue wavelengths scatter much more strongly off air molecules."),
        QuizArenaItem("sc_10", "Science & Space", "Which blood type is commonly known as the universal red-cell donor?", listOf("AB+", "O−", "O+", "AB−"), 1, "O negative red blood cells carry no A, B, or Rh antigens."),

        // ==================== MATH & LOGIC (10) ====================
        QuizArenaItem("ma_1", "Math & Logic", "What is the sum of interior angles of any convex pentagon?", listOf("360°", "540°", "720°", "480°"), 1, "Formula (n − 2) × 180° = (5 − 2) × 180° = 540°."),
        QuizArenaItem("ma_2", "Math & Logic", "If a triangle has sides 9 cm, 12 cm, and 15 cm, what kind of triangle is it?", listOf("Obtuse", "Right-angled", "Equilateral", "Acute only"), 1, "9² + 12² = 81 + 144 = 225 = 15², satisfying Pythagoras."),
        QuizArenaItem("ma_3", "Math & Logic", "What is the value of 2⁰ + 3⁰ + 5⁰?", listOf("0", "1", "3", "10"), 2, "Any nonzero number raised to the power 0 equals 1, so 1 + 1 + 1 = 3."),
        QuizArenaItem("ma_4", "Math & Logic", "What is the next number in the Fibonacci sequence: 1, 1, 2, 3, 5, 8, 13, __?", listOf("18", "20", "21", "24"), 2, "Each term is the sum of the previous two: 8 + 13 = 21."),
        QuizArenaItem("ma_5", "Math & Logic", "How many degrees are in a single interior angle of a regular hexagon?", listOf("108°", "120°", "135°", "140°"), 1, "(6 − 2) × 180° ÷ 6 = 720° ÷ 6 = 120°."),
        QuizArenaItem("ma_6", "Math & Logic", "A shirt priced at 1,000 gets a 20% discount, then 10% tax. What is the final price?", listOf("880", "900", "920", "850"), 0, "1,000 × 0.80 = 800; then 800 × 1.10 = 880."),
        QuizArenaItem("ma_7", "Math & Logic", "What is the smallest prime number greater than 20?", listOf("21", "22", "23", "25"), 2, "21 = 3×7, 22 is even, 25 = 5×5, so 23 is prime."),
        QuizArenaItem("ma_8", "Math & Logic", "If 3x − 7 = 14, what is x?", listOf("5", "7", "9", "3"), 1, "3x = 21, so x = 7."),
        QuizArenaItem("ma_9", "Math & Logic", "How many faces does a regular octahedron have?", listOf("6", "8", "12", "20"), 1, "Octa- means eight; it has 8 equilateral triangular faces."),
        QuizArenaItem("ma_10", "Math & Logic", "What is the probability of rolling a sum of 7 with two fair 6-sided dice?", listOf("1/12", "1/6", "1/9", "1/4"), 1, "There are 6 winning pairs out of 36 total outcomes: 6/36 = 1/6."),

        // ==================== WORLD & GEOGRAPHY (9) ====================
        QuizArenaItem("wg_1", "World & Geography", "Which ancient river valley sustained the Egyptian civilization?", listOf("Indus", "Tigris", "Nile", "Amazon"), 2, "Annual flooding of the Nile deposited fertile silt across Egypt."),
        QuizArenaItem("wg_2", "World & Geography", "Which country has the most natural lakes in the world?", listOf("Russia", "Canada", "Brazil", "Finland"), 1, "Canada holds more than half of the world's natural lakes."),
        QuizArenaItem("wg_3", "World & Geography", "Which strait separates Europe (Spain) from Africa (Morocco)?", listOf("Strait of Hormuz", "Strait of Gibraltar", "Bering Strait", "Malacca Strait"), 1, "At its narrowest point, Gibraltar is only about 14 km wide."),
        QuizArenaItem("wg_4", "World & Geography", "What is the capital city of Australia?", listOf("Sydney", "Melbourne", "Canberra", "Brisbane"), 2, "Canberra was purpose-built as the compromise capital in 1913."),
        QuizArenaItem("wg_5", "World & Geography", "Which desert is the largest hot desert on Earth?", listOf("Gobi", "Arabian", "Sahara", "Kalahari"), 2, "The Sahara spans roughly 9.2 million square kilometers across North Africa."),
        QuizArenaItem("wg_6", "World & Geography", "Which ocean is the deepest on the planet?", listOf("Atlantic", "Indian", "Pacific", "Arctic"), 2, "The Mariana Trench in the Pacific plunges nearly 11,000 meters deep."),
        QuizArenaItem("wg_7", "World & Geography", "Which country is known as the Land of the Rising Sun?", listOf("South Korea", "Japan", "Thailand", "New Zealand"), 1, "Nippon/Nihon literally translates to 'origin of the sun'."),
        QuizArenaItem("wg_8", "World & Geography", "Which mountain range separates the Indian subcontinent from the Tibetan Plateau?", listOf("Andes", "Alps", "Himalayas", "Rockies"), 2, "The Himalayas stretch ~2,400 km across Nepal, India, Bhutan, China, and Pakistan."),
        QuizArenaItem("wg_9", "World & Geography", "Which city is built across two continents—Europe and Asia?", listOf("Cairo", "Istanbul", "Athens", "Dubai"), 1, "The Bosphorus Strait divides Istanbul's European and Asian sides."),

        // ==================== TECH & CODING (9) ====================
        QuizArenaItem("tc_1", "Tech & Coding", "Which programming language is officially recommended for Android Jetpack Compose?", listOf("COBOL", "Kotlin", "Ruby", "PHP"), 1, "Kotlin provides concise null-safe syntax and native Compose compiler support."),
        QuizArenaItem("tc_2", "Tech & Coding", "What does HTTP status code 404 mean?", listOf("Server Crash", "Not Found", "Unauthorized", "Redirect"), 1, "404 indicates the requested resource could not be found on the server."),
        QuizArenaItem("tc_3", "Tech & Coding", "Which data structure operates strictly on LIFO (Last In, First Out)?", listOf("Queue", "Stack", "Linked List", "Hash Map"), 1, "Think of a stack of plates: the last item pushed is the first popped."),
        QuizArenaItem("tc_4", "Tech & Coding", "What is the time complexity of binary search on a sorted array?", listOf("O(n)", "O(log n)", "O(n²)", "O(1)"), 1, "Binary search halves the search range at every step."),
        QuizArenaItem("tc_5", "Tech & Coding", "Which protocol encrypts HTTPS web traffic?", listOf("FTP", "TLS", "SMTP", "DHCP"), 1, "TLS (Transport Layer Security) secures HTTPS connections."),
        QuizArenaItem("tc_6", "Tech & Coding", "What does SQL stand for?", listOf("Structured Query Language", "Simple Quick Logic", "System Queue Link", "Standard Query List"), 0, "SQL is the standard language for relational databases."),
        QuizArenaItem("tc_7", "Tech & Coding", "In Git, which command creates a new branch and switches to it immediately?", listOf("git init", "git checkout -b <name>", "git merge", "git stash"), 1, "git checkout -b (or git switch -c) creates and moves HEAD to the new branch."),
        QuizArenaItem("tc_8", "Tech & Coding", "How many bits make up 1 Byte?", listOf("4", "8", "16", "32"), 1, "One byte consists of 8 binary bits (256 possible values)."),
        QuizArenaItem("tc_9", "Tech & Coding", "Which CSS layout system is best suited for 2D rows AND columns together?", listOf("Float", "CSS Grid", "Inline Block", "Position Fixed"), 1, "CSS Grid manages both row and column tracks simultaneously."),
    )

    val riddles: List<RiddleItem> = listOf(
        RiddleItem("rd_1", "Classic", "I have cities, but no houses. I have mountains, but no trees. I have water, but no fish. What am I?", "You unfold me during trips.", "A map"),
        RiddleItem("rd_2", "Logic", "The more of this there is, the less you see. What is it?", "Happens when you turn off the lights.", "Darkness"),
        RiddleItem("rd_3", "Wordplay", "What has keys that open no locks?", "You type on it every day.", "A keyboard (or a piano)"),
        RiddleItem("rd_4", "Everyday", "What gets wetter the more it dries?", "Used right after a shower.", "A towel"),
        RiddleItem("rd_5", "Time", "What goes up and never comes down?", "Changes every birthday.", "Your age"),
        RiddleItem("rd_6", "Clever", "What has one eye, but cannot see?", "Used for sewing clothes.", "A needle"),
        RiddleItem("rd_7", "Nature", "I speak without a mouth and hear without ears. I have no body, but I come alive with wind. What am I?", "Shout in a mountain valley.", "An echo"),
        RiddleItem("rd_8", "Numbers", "If you multiply this number by any other number, the answer is always the same. What number is it?", "Found at the center of the number line.", "Zero (0)"),
        RiddleItem("rd_9", "Everyday", "What has hands and a face, but can’t hold anything or smile?", "Hangs on your wall or wrist.", "A clock"),
        RiddleItem("rd_10", "Brain Teaser", "A word of letters three, add two and fewer there will be. What word is it?", "Think about 'less'.", "Few (add 'er' → Fewer)"),
        RiddleItem("rd_11", "Classic", "What can travel around the world while staying in the same corner?", "Stuck on an envelope.", "A postage stamp"),
        RiddleItem("rd_12", "Logic", "What breaks as soon as you say its name?", "Quiet rooms have plenty of it.", "Silence"),
        RiddleItem("rd_13", "Everyday", "What has a neck, but no head?", "Holds water or soda.", "A bottle"),
        RiddleItem("rd_14", "Nature", "I am tall when I am young, and short when I am old. What am I?", "Gives light in a power cut.", "A candle"),
        RiddleItem("rd_15", "Tech", "I have a thumb and four fingers, but I am not alive. What am I?", "Worn in winter.", "A glove"),
        RiddleItem("rd_16", "Clever", "What goes through towns and over hills, yet never moves?", "Cars drive on it.", "A road"),
    )
}
