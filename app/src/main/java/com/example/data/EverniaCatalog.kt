package com.example.data

object EverniaCatalog {

    val otherProjects = listOf(
        ProjectCardInfo(
            title = "Samir Kumal Portfolio",
            description = "Personal portfolio, web engineering work, and creative showcases by the designer & developer of EVERNIA WORLD.",
            url = "https://samirkumal.netlify.app",
            tag = "PORTFOLIO",
        ),
        ProjectCardInfo(
            title = "Kumal Heritage",
            description = "Cultural heritage archive dedicated to preserving and celebrating Kumal history, language, and traditions.",
            url = "https://kumalheritage.netlify.app",
            tag = "HERITAGE",
        ),
        ProjectCardInfo(
            title = "ELEXOR FF",
            description = "Gaming, Free Fire highlights, and creative video content channel on YouTube by Samir Kumal.",
            url = "https://youtube.com/@elexor_ff?si=BwzbH6DzTaKVO9DH",
            tag = "YOUTUBE",
        ),
    )

    val discoverLinks = listOf(
        DiscoverLink("Wikipedia", "Open multilingual encyclopedia covering global knowledge.", "Reference", "https://en.wikipedia.org"),
        DiscoverLink("Khan Academy", "Free world-class lessons in math, science, and history.", "Education", "https://www.khanacademy.org"),
        DiscoverLink("MDN Web Docs", "Authoritative developer documentation for web technologies.", "Technology", "https://developer.mozilla.org"),
        DiscoverLink("BBC News", "International journalism and breaking global updates.", "News", "https://www.bbc.com/news"),
        DiscoverLink("The Kathmandu Post", "Trusted English-language news and updates from Nepal.", "Nepal News", "https://kathmandupost.com"),
        DiscoverLink("NASA Science", "Space exploration, astronomy, and Earth science discoveries.", "Science", "https://science.nasa.gov"),
        DiscoverLink("WHO Health Topics", "Global public health guides and wellness education.", "Health", "https://www.who.int/health-topics"),
    )

    val departments: List<DepartmentInfo> = listOf(
        DepartmentInfo(1, "kumal_ai", "Kumal AI", "AI Assistant", "Central AI assistant, writing, translation, summarizing & coding.", "sparkles", primaryGroup = true, tools = listOf(
            ToolInfo("kumal_chat", "Kumal Chat", "Multilingual streaming AI assistant with vision & voice.", "kumal_ai", "chat"),
            ToolInfo("ai_writer", "AI Writing Assistant", "Draft essays, emails, blogs & ideas.", "kumal_ai", "ai_prompt:writing"),
            ToolInfo("ai_summarizer", "AI Summarizer", "Condense long notes and articles clearly.", "kumal_ai", "ai_prompt:summary"),
            ToolInfo("ai_coder", "AI Coding Lab", "Copy-ready fenced code blocks, screenshot debug & explain.", "kumal_ai", "ai_prompt:coding"),
            ToolInfo("ai_brainstorm", "AI Brainstorming", "Spark fresh creative & project ideas.", "kumal_ai", "ai_prompt:brainstorm"),
        )),
        DepartmentInfo(2, "everyday_tools", "Tools", "Tools", "Clock & alarms, music player, calculators, converters, QR Studio & custom tools.", "calculate", primaryGroup = true, tools = listOf(
            ToolInfo("clock_alarm", "Clock & Alarm Studio", "Live clock, world times, alarms, 25+ wake-up songs, timer & stopwatch.", "everyday_tools", "clock_alarm"),
            ToolInfo("music_studio", "Music Studio", "Search & play previews, save offline, device songs & 25+ originals.", "everyday_tools", "music_studio"),
            ToolInfo("calc_standard", "Standard Calculator", "Fast arithmetic & percentage calculations.", "everyday_tools", "calculator"),
            ToolInfo("calc_age", "Age & Date Calculator (BS / AD)", "Exact age, BS ↔ AD converter & birthday countdown.", "everyday_tools", "age_calc"),
            ToolInfo("calc_pct", "Percentage Calculator", "Percent of value, increase & discount.", "everyday_tools", "pct_calc"),
            ToolInfo("unit_converter", "Unit Converter", "Length, weight, temperature & area.", "everyday_tools", "unit_conv"),
            ToolInfo("currency", "Currency Converter", "All world currencies including NPR, USD, INR & more.", "everyday_tools", "currency"),
            ToolInfo("word_counter", "Word & Case Counter", "Words, chars, reading time & case tools.", "everyday_tools", "word_counter"),
            ToolInfo("password_vault", "Notes & Password Vault", "AES-GCM encrypted logins & private notes with optional PIN.", "everyday_tools", "password_vault"),
            ToolInfo("password_gen", "Password Generator", "Cryptographically strong passwords.", "everyday_tools", "password_gen"),
            ToolInfo("random_gen", "Random Number", "Custom min-max random number draw.", "everyday_tools", "random_gen"),
            ToolInfo("qr_gen", "QR Code Studio", "Real scannable QR codes, PNG/SVG & verify.", "everyday_tools", "qr_gen"),
            ToolInfo("breathing", "Breathing & Relax Timer", "Guided 4-7-8 calm and box breathing timer with cycle counter.", "everyday_tools", "breathing"),
            ToolInfo("compass_level", "Compass & Bubble Level", "Real sensor compass heading and surface spirit level.", "everyday_tools", "compass_level"),
            ToolInfo("decision_tools", "Decision Spinner, Coin & Dice", "Spin wheel, coin flip, and 1–2 dice roller.", "everyday_tools", "decision_tools"),
            ToolInfo("electricity_bill", "Electricity Bill Estimator", "NEA-style domestic slab bill estimator (5A–60A).", "everyday_tools", "electricity_bill"),
            ToolInfo("emergency_sos", "Emergency & SOS Numbers", "Quick dial Nepal police, ambulance, fire & helpline numbers.", "everyday_tools", "emergency_sos"),
            ToolInfo("emi_sip_calc", "EMI, Loan & SIP Calculator", "Monthly loan EMI and SIP savings estimator with breakdown.", "everyday_tools", "emi_sip_calc"),
            ToolInfo("flashlight", "Flashlight & SOS Light", "Torch control, Morse SOS blink, and bright white screen.", "everyday_tools", "flashlight"),
            ToolInfo("fuel_calc", "Fuel & Trip Cost Calculator", "Distance, mileage, fuel price, round-trip & split cost.", "everyday_tools", "fuel_calc"),
            ToolInfo("land_converter", "Nepali Land & Area Converter", "Ropani–Aana–Paisa–Daam, Bigha–Kattha–Dhur, Sq.ft & Acre.", "everyday_tools", "land_converter"),
            ToolInfo("qr_scanner", "QR & Barcode Image Reader", "Scan QR codes and barcodes from gallery photos offline.", "everyday_tools", "qr_scanner"),
            ToolInfo("tip_vat_calc", "Tip, Discount & VAT Calculator", "Discount %, VAT/tax %, tip % and bill split calculator.", "everyday_tools", "tip_vat_calc"),
            ToolInfo("typing_test", "Typing Speed Test", "Practice English & Nepali typing with live WPM and accuracy.", "everyday_tools", "typing_test"),
            ToolInfo("aspect_ratio", "Aspect Ratio & Resolution", "Simplify 16:9/9:16/4:5 ratios and scale pixels cleanly.", "everyday_tools", "aspect_ratio"),
            ToolInfo("body_metrics", "BMI, BMR & Calorie Calculator", "Calculate BMI, healthy weight range, BMR & daily TDEE.", "everyday_tools", "body_metrics"),
            ToolInfo("color_studio", "Color Picker & Palette Studio", "Mix RGB sliders, copy HEX/RGB/HSL & matching harmonies.", "everyday_tools", "color_studio"),
            ToolInfo("ci_fd_calc", "Compound Interest & FD Calc", "Bank FD maturity, CI vs SI comparison & growth bar.", "everyday_tools", "ci_fd_calc"),
            ToolInfo("fraction_calc", "Fraction, HCF/LCM & Factors", "Simplify fractions/ratios, GCD, LCM & prime factorization.", "everyday_tools", "fraction_calc"),
            ToolInfo("json_formatter", "JSON Formatter & Validator", "Pretty-print, minify & validate JSON syntax offline.", "everyday_tools", "json_formatter"),
            ToolInfo("morse_cipher", "Morse, Base64 & Cipher Lab", "Encode/decode Morse (with audio beep), Base64 & Caesar cipher.", "everyday_tools", "morse_cipher"),
            ToolInfo("tally_counter", "Multi-Counter & Tally", "Save multiple tap counters for gym, inventory or chants.", "everyday_tools", "tally_counter"),
            ToolInfo("base_converter", "Number System Converter", "Decimal, Binary, Octal & Hexadecimal converter + ASCII.", "everyday_tools", "base_converter"),
            ToolInfo("periodic_table", "Periodic Table (118 Elements)", "Search & tap all 118 elements for mass & category.", "everyday_tools", "periodic_table"),
            ToolInfo("roman_numeral", "Roman Numeral Converter", "Convert numbers (1–3999) ↔ Roman numerals instantly.", "everyday_tools", "roman_numeral"),
            ToolInfo("sleep_cycle", "Sleep Cycle Calculator", "Optimal bedtimes and wake-up alarms by 90-min cycles.", "everyday_tools", "sleep_cycle"),
            ToolInfo("text_diff", "Text Compare & Diff Checker", "Compare two texts line-by-line with added/removed highlights.", "everyday_tools", "text_diff"),
            ToolInfo("timezone_calc", "Time Zone Meeting Converter", "Convert NPT & world city times across 10 major zones.", "everyday_tools", "timezone_calc"),
            ToolInfo("unit_price", "Unit Price Comparator", "Compare 2–4 packs by price & qty to spot the best deal.", "everyday_tools", "unit_price"),
        )),
        DepartmentInfo(3, "market", "Buy & Sell Market", "Market", "Search products with stock & photos across stores, or post items to buy/sell.", "shopping_bag", primaryGroup = true, tools = listOf(
            ToolInfo("marketplace_hub", "Buy & Sell / E-Commerce", "Search products, compare stores & post listings.", "market", "market"),
            ToolInfo("shop_list", "Shopping List", "Track items before you buy.", "market", "tasks:shopping"),
            ToolInfo("shop_compare", "AI Buyer's Guide", "Compare specifications before buying.", "market", "ai_prompt:shopping"),
        )),
        DepartmentInfo(4, "education", "Learn & Education", "Education", "Graph lab, proof generator, formulas, study alarms, essay studio, speed math & AI tutor.", "school", primaryGroup = true, tools = listOf(
            ToolInfo("graph_lab", "Graph Lab & Instant Solvers", "Interactive GeoGebra-style plotter + CI, Quadratic & AS/GS solvers.", "education", "graph_lab"),
            ToolInfo("math_proof_lab", "Math Logic & Proof Generator", "Endless Prove-That questions with hints & full proofs.", "education", "math_proof_lab"),
            ToolInfo("formula_vault", "Formula & Cheat-Sheet Vault", "Syllabus bullet directory with clean Unicode math & Opt Math.", "education", "formula_vault"),
            ToolInfo("study_schedule", "Daily Study Timetable", "From → To study blocks with Start & End ringing alarms.", "education", "study_schedule"),
            ToolInfo("essay_studio", "Essay & Answer Studio", "Write mark-based answers (no sample needed) or grade drafts.", "education", "essay_studio"),
            ToolInfo("photo_solver", "Homework & Exam Photo Solver", "Snap a question photo for step-by-step solutions.", "education", "ai_prompt:solver"),
            ToolInfo("pomodoro_timer", "Pomodoro Focus Timer", "25/5, 50/10 & 15/3 timed focus blocks & session tracker.", "education", "pomodoro"),
            ToolInfo("speed_math", "Speed Mental Math Arena", "+, −, ×, ÷ & BODMAS sprints with global leaderboard.", "education", "speed_math"),
            ToolInfo("mindmap_gen", "Mind-Map & Memory Tricks", "Turn chapters or note photos into outlines & mnemonics.", "education", "ai_prompt:mindmap"),
            ToolInfo("feynman_eli10", "Feynman Simplifier (ELI10)", "Break hard concepts into simple analogies + self-test.", "education", "ai_prompt:feynman"),
            ToolInfo("study_planner", "AI Exam Plan Builder", "Custom daily plans for SEE, +2/NEB, IOE, IELTS & more.", "education", "ai_prompt:study_plan"),
            ToolInfo("ai_tutor", "AI Tutor", "Step-by-step math, science & exam tutoring.", "education", "ai_prompt:tutor"),
            ToolInfo("quiz_gen", "Quiz Generator", "Interactive AI multiple-choice quizzes from text or photos.", "education", "quiz"),
            ToolInfo("flashcards", "Flashcard Creator", "Tap-to-flip AI study flashcards from notes or photos.", "education", "flashcards"),
            ToolInfo("grade_calc", "Grade / GPA Calculator", "Weighted average & GPA calculator.", "education", "grade_calc"),
        )),
        DepartmentInfo(5, "money", "Money & Planning", "Money", "Budget ledger, expense/income tracker, profit & bill splitter.", "wallet", primaryGroup = true, tools = listOf(
            ToolInfo("money_ledger", "Expense & Income Tracker", "Track income, expenses & savings goals.", "money", "money_ledger"),
            ToolInfo("bill_splitter", "Bill Splitter", "Split bills & tips evenly across friends.", "money", "bill_splitter"),
            ToolInfo("profit_calc", "Profit & Margin Calc", "Business cost, revenue & profit margin.", "money", "profit_calc"),
        )),
        DepartmentInfo(6, "creative", "Creative Studio", "Creative", "Poster & card designer, stories, brand names & visual captions.", "palette", primaryGroup = true, tools = listOf(
            ToolInfo("poster_studio", "Poster & Card Designer", "Add photos, style flyers & save HD PNGs offline.", "creative", "poster_studio"),
            ToolInfo("caption_gen", "Caption & Social Ideas", "Attach a photo for catchy captions & hashtags.", "creative", "ai_prompt:caption"),
            ToolInfo("story_gen", "Story Generator", "Craft vivid stories from ideas or photos.", "creative", "ai_prompt:story"),
            ToolInfo("brand_gen", "Brand Name Generator", "Names & taglines from text or logo sketch.", "creative", "ai_prompt:brand"),
            ToolInfo("poster_ideas", "Poster & Content Copy", "Headlines & ad copy from your photos.", "creative", "ai_prompt:poster"),
        )),
        DepartmentInfo(7, "life_organizer", "Life Organizer", "Organizer", "Notes, encrypted vault, to-dos, habits, goals & reminders.", "checklist", primaryGroup = true, tools = listOf(
            ToolInfo("notes", "Personal Notes", "Create, organize & sync personal notes.", "life_organizer", "notes"),
            ToolInfo("vault_organizer", "Encrypted Password Vault", "AES-GCM protected passwords & private notes.", "life_organizer", "password_vault"),
            ToolInfo("tasks", "To-Do & Task Manager", "Track daily priorities and reminders.", "life_organizer", "tasks:task"),
            ToolInfo("habits", "Habit Tracker", "Build daily streaks and positive routines.", "life_organizer", "tasks:habit"),
            ToolInfo("goals", "Goal Tracker", "Set and complete meaningful milestones.", "life_organizer", "tasks:goal"),
        )),
        DepartmentInfo(8, "file_studio", "File & Photo Studio", "Photos & Files", "Image compressor, resizer, JPG/PNG converter & save tools.", "folder", primaryGroup = true, tools = listOf(
            ToolInfo("image_studio", "Photo Resizer & Saver", "Resize, compress, save to Gallery & share.", "file_studio", "image_studio"),
            ToolInfo("doc_assistant", "AI Document Assistant", "Paste text or notes to extract key points.", "file_studio", "ai_prompt:document"),
        )),
        DepartmentInfo(9, "language", "Language & Translation", "Language", "Translation, grammar fix, rewrite, email & speech.", "translate", primaryGroup = true, tools = listOf(
            ToolInfo("translator", "AI Translator", "Translate across global languages instantly.", "language", "translator"),
            ToolInfo("grammar_fix", "Grammar & Rewrite", "Polish tone, clarity & sentence flow.", "language", "ai_prompt:grammar"),
            ToolInfo("email_writer", "Email & Message Writer", "Professional emails & polite messages.", "language", "ai_prompt:email"),
            ToolInfo("tts_studio", "Text-to-Speech Studio", "Listen to any text read aloud offline.", "language", "tts"),
        )),
        DepartmentInfo(10, "weather", "Weather", "Weather", "Auto-locate GPS weather & full 7-day global forecast.", "cloud", primaryGroup = true, tools = listOf(
            ToolInfo("live_weather", "Live Weather (GPS & Search)", "Detect your location or search any city.", "weather", "weather"),
        )),
        DepartmentInfo(11, "family", "Family Space", "Family", "Shopping lists, household plans, reminders & shared notes.", "home", primaryGroup = true, tools = listOf(
            ToolInfo("family_shopping", "Family Shopping List", "Organized household grocery list.", "family", "tasks:shopping"),
            ToolInfo("family_reminders", "Family Reminders", "Track events, chores & appointments.", "family", "tasks:reminder"),
        )),
        DepartmentInfo(12, "discover", "Discover", "Discover", "Trusted websites, educational hubs, and curated global links.", "explore", primaryGroup = true, tools = listOf(
            ToolInfo("discover_links", "Curated Web Directory", "Hand-picked trusted global links.", "discover", "discover"),
        )),
        DepartmentInfo(13, "health", "Health & Wellness", "Wellness", "Healthy habits, sleep planner, hydration & lifestyle guides.", "favorite", tools = listOf(
            ToolInfo("bmi_wellness", "Wellness & Hydration Guide", "General daily hydration & sleep estimate.", "health", "wellness"),
            ToolInfo("health_habits", "Healthy Habit Tracker", "Daily sleep, movement & water habits.", "health", "tasks:habit"),
        )),
        DepartmentInfo(14, "travel", "Travel & Explore", "Travel", "Trip planner, departure alarms, packing checklist & destination guides.", "flight", tools = listOf(
            ToolInfo("travel_schedule", "Travel Time & Alarms", "Schedule flights, buses, hotel & packing with real ringing alarms.", "travel", "travel_schedule"),
            ToolInfo("trip_planner", "AI Travel Planner", "Custom itineraries & local highlights.", "travel", "ai_prompt:travel"),
            ToolInfo("packing_list", "Packing Checklist", "Keep track of trip essentials with reminders.", "travel", "tasks:reminder"),
        )),
        DepartmentInfo(15, "news", "News & Updates", "News", "Daily newspaper for Nepal and every country worldwide, plus trusted news sources.", "newspaper", primaryGroup = true, tools = listOf(
            ToolInfo("daily_newspaper", "Daily Newspaper", "Nepal by default — search & switch to any country worldwide.", "news", "daily_news"),
            ToolInfo("news_directory", "Global & Nepal News", "Direct links to verified publishers.", "news", "discover:News"),
        )),
        DepartmentInfo(16, "career", "Career & Growth", "Career", "Resume/CV writer, cover letter, interview prep & job tracker.", "work", tools = listOf(
            ToolInfo("resume_builder", "AI Resume & Cover Letter", "Tailored CV summaries & cover letters.", "career", "ai_prompt:resume"),
            ToolInfo("interview_prep", "Interview Practice", "Mock Q&A and feedback with Kumal AI.", "career", "ai_prompt:interview"),
            ToolInfo("job_tracker", "Job Application Tracker", "Track roles, stages & follow-ups.", "career", "tasks:job"),
        )),
        DepartmentInfo(17, "business", "Business Center", "Business", "Product ad posters, photo-based sales copy & profit calculator.", "store", tools = listOf(
            ToolInfo("biz_poster", "Product Ad & Poster Maker", "Add product photos, price badges & save promo PNGs.", "business", "poster_studio:business"),
            ToolInfo("biz_marketing", "Product Description AI", "Attach a product photo for sales copy & highlights.", "business", "ai_prompt:marketing"),
            ToolInfo("biz_margin", "Pricing & Margin Calc", "Set smart retail prices & margins.", "business", "profit_calc"),
        )),
        DepartmentInfo(18, "entertainment", "Entertainment", "Fun & Games", "Trivia quizzes, riddles, brain teasers & daily challenges.", "sports_esports", tools = listOf(
            ToolInfo("trivia_game", "Trivia & Riddles Arena", "Brain teasers & trivia challenges.", "entertainment", "trivia"),
        )),
        DepartmentInfo(19, "community", "Community", "Community", "Share posts, feedback, suggestions & discussions.", "forum", tools = listOf(
            ToolInfo("community_feed", "Community Discussions", "Share ideas, posts & feedback together.", "community", "community"),
        )),
    ).map { dept ->
        dept.copy(tools = dept.tools.sortedBy { it.name.lowercase(java.util.Locale.ROOT) })
    }.sortedBy { it.name.lowercase(java.util.Locale.ROOT) }

    val allTools: List<ToolInfo> = departments
        .flatMap { it.tools }
        .sortedBy { it.name.lowercase(java.util.Locale.ROOT) }

    val triviaBank = listOf(
        TriviaItem("Which ancient pillar inscription in Nepal is famous from King Manadeva I?", listOf("Lumbini Pillar", "Changu Narayan Pillar", "Swayambhu Slab", "Janakpur Stele"), 1, "King Manadeva I erected the Changu Narayan pillar inscription in 464 CE during the Licchavi period."),
        TriviaItem("What is the highest peak on Earth, known as Sagarmatha in Nepal?", listOf("K2", "Kangchenjunga", "Mount Everest", "Lhotse"), 2, "Mount Everest (Sagarmatha) rises to 8,848.86 meters above sea level."),
        TriviaItem("Which city is famous for the towering five-tiered Nyatapola Temple?", listOf("Pokhara", "Bhaktapur", "Lumbini", "Biratnagar"), 1, "Nyatapola Temple stands in Taumadhi Square, Bhaktapur, built in 1702 CE by King Bhupatindra Malla."),
        TriviaItem("Which river valley was home to the ancient Egyptian civilization?", listOf("Indus", "Tigris", "Nile", "Amazon"), 2, "The annual flooding of the Nile sustained agriculture and monumental civilization in Ancient Egypt."),
        TriviaItem("What is the chemical symbol for the element Gold?", listOf("Gd", "Go", "Au", "Ag"), 2, "Au comes from the Latin word 'aurum', meaning shining dawn."),
        TriviaItem("Which programming language is officially recommended for modern Android Jetpack Compose apps?", listOf("COBOL", "Kotlin", "Ruby", "PHP"), 1, "Kotlin is Google's preferred language for modern Android and Jetpack Compose development."),
    )
}
