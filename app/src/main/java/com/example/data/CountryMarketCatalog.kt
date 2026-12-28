package com.example.data

import android.content.Context
import java.net.URLEncoder

data class MarketStoreLink(
    val name: String,
    val searchUrl: (String) -> String,
)

data class CountryMarketConfig(
    val countryCode: String,
    val currencyHint: String,
    val defaultCityHint: String,
    val shoppingStores: List<MarketStoreLink>,
    val foodDeliveryStores: List<MarketStoreLink>,
    val flightStores: List<MarketStoreLink>,
    val busStores: List<MarketStoreLink>,
    val ridePlatforms: List<MarketStoreLink>,
)

object CountryMarketCatalog {
    private const val PREFS_NAME = "evernia_market_prefs"
    private const val KEY_COUNTRY_CODE = "selected_country_code"

    fun getSelectedCountryCode(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_COUNTRY_CODE, "NP").orEmpty().uppercase()
        return if (WorldCountries.all.any { it.code == saved }) saved else "NP"
    }

    fun setSelectedCountryCode(context: Context, code: String) {
        val clean = code.trim().uppercase()
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_COUNTRY_CODE, clean)
            .apply()
    }

    fun countryFor(code: String): WorldCountry {
        val clean = code.trim().uppercase()
        return WorldCountries.all.firstOrNull { it.code == clean } ?: WorldCountries.all.first()
    }

    private fun enc(raw: String, fallback: String = "phone"): String =
        URLEncoder.encode(raw.trim().ifBlank { fallback }, "UTF-8")

    private fun encFood(raw: String): String = enc(raw, "food")

    private fun amazonDomainFor(code: String): String = when (code) {
        "IN" -> "amazon.in"
        "GB" -> "amazon.co.uk"
        "CA" -> "amazon.ca"
        "AU" -> "amazon.com.au"
        "JP" -> "amazon.co.jp"
        "DE" -> "amazon.de"
        "FR" -> "amazon.fr"
        "IT" -> "amazon.it"
        "ES" -> "amazon.es"
        "NL" -> "amazon.nl"
        "SE" -> "amazon.se"
        "PL" -> "amazon.pl"
        "BE" -> "amazon.com.be"
        "AE" -> "amazon.ae"
        "SA" -> "amazon.sa"
        "EG" -> "amazon.eg"
        "TR" -> "amazon.com.tr"
        "SG" -> "amazon.sg"
        "BR" -> "amazon.com.br"
        "MX" -> "amazon.com.mx"
        "ZA" -> "amazon.co.za"
        else -> "amazon.com"
    }

    private fun googleShopping(countryName: String): MarketStoreLink = MarketStoreLink("Google Shopping") { q ->
        "https://www.google.com/search?tbm=shop&q=${enc(q)}+${enc(countryName, "")}"
    }

    private fun googleFlights(cityHint: String): MarketStoreLink = MarketStoreLink("Google Flights") { q ->
        "https://www.google.com/travel/flights?q=${enc(q.ifBlank { "flights $cityHint" })}"
    }

    private val skyscanner = MarketStoreLink("Skyscanner") { _ -> "https://www.skyscanner.net/" }
    private val bookingFlights = MarketStoreLink("Expedia") { _ -> "https://www.expedia.com/Flights" }
    private val aliExpress = MarketStoreLink("AliExpress") { q ->
        "https://www.aliexpress.com/wholesale?SearchText=${enc(q)}"
    }
    private val ebay = MarketStoreLink("eBay") { q ->
        "https://www.ebay.com/sch/i.html?_nkw=${enc(q)}"
    }

    private fun amazonLink(code: String): MarketStoreLink {
        val domain = amazonDomainFor(code)
        val label = if (domain == "amazon.com") "Amazon" else "Amazon.${domain.substringAfter("amazon.")}"
        return MarketStoreLink(label) { q -> "https://www.$domain/s?k=${enc(q)}" }
    }

    fun forCountry(code: String): CountryMarketConfig {
        val country = countryFor(code)
        val c = country.code
        val name = country.name

        return when (c) {
            "NP" -> CountryMarketConfig(
                countryCode = c,
                currencyHint = "NPR 65,000",
                defaultCityHint = "Kathmandu Nepal",
                shoppingStores = listOf(
                    MarketStoreLink("Daraz") { q -> "https://www.daraz.com.np/catalog/?q=${enc(q)}" },
                    MarketStoreLink("Hamrobazaar") { q -> "https://hamrobazaar.com/search/product?q=${enc(q)}" },
                    MarketStoreLink("Sastodeal") { q -> "https://www.google.com/search?q=sastodeal+${enc(q)}" },
                    MarketStoreLink("Thulo") { q -> "https://www.google.com/search?q=thulo+nepal+${enc(q)}" },
                    aliExpress,
                    amazonLink(c),
                    googleShopping(name),
                ),
                foodDeliveryStores = listOf(
                    MarketStoreLink("Foodmandu") { q -> "https://foodmandu.com/Restaurant/Index?q=${encFood(q)}" },
                    MarketStoreLink("Pathao Food") { q -> "https://www.google.com/search?q=pathao+food+nepal+${encFood(q)}" },
                    MarketStoreLink("Bhojdeals") { q -> "https://www.bhojdeals.com/?s=${encFood(q)}" },
                    MarketStoreLink("Daraz Mart") { q -> "https://www.daraz.com.np/catalog/?q=${encFood(q)}" },
                    MarketStoreLink("Foodmario") { q -> "https://www.google.com/search?q=foodmario+nepal+${encFood(q)}" },
                ),
                flightStores = listOf(
                    MarketStoreLink("Buddha Air") { _ -> "https://www.buddhaair.com/" },
                    MarketStoreLink("Yeti Airlines") { _ -> "https://www.yetiairlines.com/" },
                    MarketStoreLink("Shree Airlines") { _ -> "https://www.shreeairlines.com/" },
                    googleFlights("Kathmandu to Pokhara"),
                    skyscanner,
                ),
                busStores = listOf(
                    MarketStoreLink("BusSewa") { _ -> "https://bussewa.com/" },
                    MarketStoreLink("eSewa Bus") { _ -> "https://esewa.com.np/#/home" },
                    MarketStoreLink("Khalti Bus") { _ -> "https://khalti.com/" },
                    MarketStoreLink("Sajha Yatayat") { _ -> "https://sajhayatayat.com.np/" },
                ),
                ridePlatforms = listOf(
                    MarketStoreLink("Pathao") { _ -> "https://pathao.com/np/" },
                    MarketStoreLink("inDrive") { _ -> "https://indrive.com/" },
                    MarketStoreLink("Tootle") { _ -> "https://tootle.today/" },
                ),
            )

            "IN" -> CountryMarketConfig(
                countryCode = c,
                currencyHint = "INR 12,999",
                defaultCityHint = "New Delhi India",
                shoppingStores = listOf(
                    amazonLink(c),
                    MarketStoreLink("Flipkart") { q -> "https://www.flipkart.com/search?q=${enc(q)}" },
                    MarketStoreLink("Myntra") { q -> "https://www.myntra.com/${enc(q)}" },
                    MarketStoreLink("Meesho") { q -> "https://www.meesho.com/search?q=${enc(q)}" },
                    MarketStoreLink("AJIO") { q -> "https://www.ajio.com/search/?text=${enc(q)}" },
                    googleShopping(name),
                ),
                foodDeliveryStores = listOf(
                    MarketStoreLink("Zomato") { q -> "https://www.zomato.com/search?q=${encFood(q)}" },
                    MarketStoreLink("Swiggy") { q -> "https://www.swiggy.com/search?query=${encFood(q)}" },
                    MarketStoreLink("Blinkit") { q -> "https://blinkit.com/s/?q=${encFood(q)}" },
                    MarketStoreLink("Zepto") { q -> "https://www.zeptonow.com/search?query=${encFood(q)}" },
                ),
                flightStores = listOf(
                    MarketStoreLink("MakeMyTrip") { _ -> "https://www.makemytrip.com/flights/" },
                    MarketStoreLink("IndiGo") { _ -> "https://www.goindigo.in/" },
                    MarketStoreLink("Cleartrip") { _ -> "https://www.cleartrip.com/flights" },
                    googleFlights("Delhi to Mumbai"),
                    skyscanner,
                ),
                busStores = listOf(
                    MarketStoreLink("RedBus") { _ -> "https://www.redbus.in/" },
                    MarketStoreLink("AbhiBus") { _ -> "https://www.abhibus.com/" },
                    MarketStoreLink("IRCTC Rail") { _ -> "https://www.irctc.co.in/" },
                ),
                ridePlatforms = listOf(
                    MarketStoreLink("Uber") { _ -> "https://m.uber.com/" },
                    MarketStoreLink("Ola") { _ -> "https://www.olacabs.com/" },
                    MarketStoreLink("Rapido") { _ -> "https://www.rapido.bike/" },
                ),
            )

            "US" -> CountryMarketConfig(
                countryCode = c,
                currencyHint = "USD 199",
                defaultCityHint = "New York USA",
                shoppingStores = listOf(
                    amazonLink(c),
                    MarketStoreLink("Walmart") { q -> "https://www.walmart.com/search?q=${enc(q)}" },
                    MarketStoreLink("Target") { q -> "https://www.target.com/s?searchTerm=${enc(q)}" },
                    MarketStoreLink("Best Buy") { q -> "https://www.bestbuy.com/site/searchpage.jsp?st=${enc(q)}" },
                    ebay,
                    googleShopping(name),
                ),
                foodDeliveryStores = listOf(
                    MarketStoreLink("DoorDash") { q -> "https://www.doordash.com/search/store/${encFood(q)}/" },
                    MarketStoreLink("Uber Eats") { q -> "https://www.ubereats.com/search?q=${encFood(q)}" },
                    MarketStoreLink("Grubhub") { q -> "https://www.grubhub.com/search?queryText=${encFood(q)}" },
                    MarketStoreLink("Instacart") { q -> "https://www.instacart.com/store/s?k=${encFood(q)}" },
                ),
                flightStores = listOf(googleFlights("New York to Los Angeles"), MarketStoreLink("Kayak") { _ -> "https://www.kayak.com/flights" }, skyscanner, bookingFlights),
                busStores = listOf(
                    MarketStoreLink("Greyhound") { _ -> "https://www.greyhound.com/" },
                    MarketStoreLink("FlixBus") { _ -> "https://www.flixbus.com/" },
                    MarketStoreLink("Amtrak") { _ -> "https://www.amtrak.com/" },
                ),
                ridePlatforms = listOf(
                    MarketStoreLink("Uber") { _ -> "https://m.uber.com/" },
                    MarketStoreLink("Lyft") { _ -> "https://www.lyft.com/" },
                ),
            )

            "GB" -> CountryMarketConfig(
                countryCode = c,
                currencyHint = "GBP 150",
                defaultCityHint = "London UK",
                shoppingStores = listOf(
                    amazonLink(c),
                    MarketStoreLink("Argos") { q -> "https://www.argos.co.uk/search/${enc(q)}/" },
                    MarketStoreLink("Currys") { q -> "https://www.currys.co.uk/search?q=${enc(q)}" },
                    ebay,
                    googleShopping(name),
                ),
                foodDeliveryStores = listOf(
                    MarketStoreLink("Deliveroo") { q -> "https://deliveroo.co.uk/search?q=${encFood(q)}" },
                    MarketStoreLink("Uber Eats") { q -> "https://www.ubereats.com/gb/search?q=${encFood(q)}" },
                    MarketStoreLink("Just Eat") { q -> "https://www.just-eat.co.uk/search?q=${encFood(q)}" },
                ),
                flightStores = listOf(googleFlights("London to Manchester"), skyscanner, MarketStoreLink("Trainline") { _ -> "https://www.thetrainline.com/" }),
                busStores = listOf(
                    MarketStoreLink("National Express") { _ -> "https://www.nationalexpress.com/" },
                    MarketStoreLink("FlixBus") { _ -> "https://www.flixbus.co.uk/" },
                    MarketStoreLink("Megabus") { _ -> "https://uk.megabus.com/" },
                ),
                ridePlatforms = listOf(
                    MarketStoreLink("Uber") { _ -> "https://m.uber.com/" },
                    MarketStoreLink("Bolt") { _ -> "https://bolt.eu/" },
                    MarketStoreLink("FREE NOW") { _ -> "https://www.free-now.com/" },
                ),
            )

            "AE", "SA", "QA", "KW", "OM", "BH" -> CountryMarketConfig(
                countryCode = c,
                currencyHint = if (c == "SA") "SAR 450" else "AED 450",
                defaultCityHint = name,
                shoppingStores = listOf(
                    amazonLink(if (c == "SA") "SA" else "AE"),
                    MarketStoreLink("Noon") { q -> "https://www.noon.com/uae-en/search/?q=${enc(q)}" },
                    MarketStoreLink("Sharaf DG") { q -> "https://uae.sharafdg.com/?q=${enc(q)}" },
                    MarketStoreLink("Lulu") { q -> "https://www.luluhypermarket.com/en-ae/search/?text=${enc(q)}" },
                    aliExpress,
                    googleShopping(name),
                ),
                foodDeliveryStores = listOf(
                    MarketStoreLink("Talabat") { q -> "https://www.talabat.com/search?query=${encFood(q)}" },
                    MarketStoreLink("Deliveroo") { q -> "https://deliveroo.ae/search?q=${encFood(q)}" },
                    MarketStoreLink("Careem Food") { _ -> "https://www.careem.com/" },
                    MarketStoreLink("Noon Food") { _ -> "https://food.noon.com/" },
                ),
                flightStores = listOf(googleFlights(name), MarketStoreLink("Emirates") { _ -> "https://www.emirates.com/" }, MarketStoreLink("FlyDubai") { _ -> "https://www.flydubai.com/" }, skyscanner),
                busStores = listOf(
                    MarketStoreLink("RTA Bus") { _ -> "https://www.rta.ae/" },
                    MarketStoreLink("SAPTCO") { _ -> "https://www.saptco.com.sa/" },
                    MarketStoreLink("Google Transit") { _ -> "https://www.google.com/maps/search/bus+station+$name" },
                ),
                ridePlatforms = listOf(
                    MarketStoreLink("Careem") { _ -> "https://www.careem.com/" },
                    MarketStoreLink("Uber") { _ -> "https://m.uber.com/" },
                    MarketStoreLink("Bolt") { _ -> "https://bolt.eu/" },
                ),
            )

            "AU", "NZ" -> CountryMarketConfig(
                countryCode = c,
                currencyHint = if (c == "NZ") "NZD 250" else "AUD 250",
                defaultCityHint = name,
                shoppingStores = listOf(
                    amazonLink(c),
                    MarketStoreLink("JB Hi-Fi") { q -> "https://www.jbhifi.com.au/search?query=${enc(q)}" },
                    MarketStoreLink("Kogan") { q -> "https://www.kogan.com/au/shop/?q=${enc(q)}" },
                    ebay,
                    googleShopping(name),
                ),
                foodDeliveryStores = listOf(
                    MarketStoreLink("Uber Eats") { q -> "https://www.ubereats.com/au/search?q=${encFood(q)}" },
                    MarketStoreLink("Menulog") { q -> "https://www.menulog.com.au/search?q=${encFood(q)}" },
                    MarketStoreLink("DoorDash") { q -> "https://www.doordash.com/search/store/${encFood(q)}/" },
                ),
                flightStores = listOf(googleFlights(name), MarketStoreLink("Qantas") { _ -> "https://www.qantas.com/" }, skyscanner),
                busStores = listOf(
                    MarketStoreLink("Greyhound AU") { _ -> "https://www.greyhound.com.au/" },
                    MarketStoreLink("InterCity NZ") { _ -> "https://www.intercity.co.nz/" },
                    MarketStoreLink("Google Transit") { _ -> "https://www.google.com/maps/search/bus+terminal+$name" },
                ),
                ridePlatforms = listOf(
                    MarketStoreLink("Uber") { _ -> "https://m.uber.com/" },
                    MarketStoreLink("DiDi") { _ -> "https://www.didiglobal.com/" },
                    MarketStoreLink("Ola") { _ -> "https://www.olacabs.com/" },
                ),
            )

            "CA" -> CountryMarketConfig(
                countryCode = c,
                currencyHint = "CAD 220",
                defaultCityHint = "Toronto Canada",
                shoppingStores = listOf(
                    amazonLink(c),
                    MarketStoreLink("Walmart CA") { q -> "https://www.walmart.ca/search?q=${enc(q)}" },
                    MarketStoreLink("Best Buy CA") { q -> "https://www.bestbuy.ca/en-ca/search?search=${enc(q)}" },
                    ebay,
                    googleShopping(name),
                ),
                foodDeliveryStores = listOf(
                    MarketStoreLink("SkipTheDishes") { _ -> "https://www.skipthedishes.com/" },
                    MarketStoreLink("Uber Eats") { q -> "https://www.ubereats.com/ca/search?q=${encFood(q)}" },
                    MarketStoreLink("DoorDash") { q -> "https://www.doordash.com/search/store/${encFood(q)}/" },
                ),
                flightStores = listOf(googleFlights("Toronto to Vancouver"), MarketStoreLink("Air Canada") { _ -> "https://www.aircanada.com/" }, skyscanner),
                busStores = listOf(
                    MarketStoreLink("FlixBus") { _ -> "https://www.flixbus.ca/" },
                    MarketStoreLink("VIA Rail") { _ -> "https://www.viarail.ca/" },
                    MarketStoreLink("Megabus") { _ -> "https://ca.megabus.com/" },
                ),
                ridePlatforms = listOf(
                    MarketStoreLink("Uber") { _ -> "https://m.uber.com/" },
                    MarketStoreLink("Lyft") { _ -> "https://www.lyft.com/" },
                ),
            )

            "JP" -> CountryMarketConfig(
                countryCode = c,
                currencyHint = "JPY 18,000",
                defaultCityHint = "Tokyo Japan",
                shoppingStores = listOf(
                    amazonLink(c),
                    MarketStoreLink("Rakuten") { q -> "https://search.rakuten.co.jp/search/mall/${enc(q)}/" },
                    MarketStoreLink("Yahoo! Shop") { q -> "https://shopping.yahoo.co.jp/search?p=${enc(q)}" },
                    MarketStoreLink("Mercari") { q -> "https://jp.mercari.com/search?keyword=${enc(q)}" },
                    googleShopping(name),
                ),
                foodDeliveryStores = listOf(
                    MarketStoreLink("Uber Eats") { q -> "https://www.ubereats.com/jp/search?q=${encFood(q)}" },
                    MarketStoreLink("Demae-can") { _ -> "https://demae-can.com/" },
                    MarketStoreLink("Wolt") { _ -> "https://wolt.com/en/jpn" },
                ),
                flightStores = listOf(googleFlights("Tokyo to Osaka"), MarketStoreLink("ANA") { _ -> "https://www.ana.co.jp/" }, skyscanner),
                busStores = listOf(
                    MarketStoreLink("Willer Bus") { _ -> "https://willerexpress.com/" },
                    MarketStoreLink("JR Pass") { _ -> "https://japanrailpass.net/" },
                ),
                ridePlatforms = listOf(
                    MarketStoreLink("GO Taxi") { _ -> "https://go.mo-t.com/" },
                    MarketStoreLink("Uber") { _ -> "https://m.uber.com/" },
                ),
            )

            "KR" -> CountryMarketConfig(
                countryCode = c,
                currencyHint = "KRW 150,000",
                defaultCityHint = "Seoul Korea",
                shoppingStores = listOf(
                    MarketStoreLink("Coupang") { q -> "https://www.coupang.com/np/search?q=${enc(q)}" },
                    MarketStoreLink("Gmarket") { q -> "https://browse.gmarket.co.kr/search?keyword=${enc(q)}" },
                    MarketStoreLink("11st") { q -> "https://search.11st.co.kr/Search.tmall?kwd=${enc(q)}" },
                    aliExpress,
                    googleShopping(name),
                ),
                foodDeliveryStores = listOf(
                    MarketStoreLink("Baemin") { _ -> "https://www.baemin.com/" },
                    MarketStoreLink("Coupang Eats") { _ -> "https://www.coupangeats.com/" },
                    MarketStoreLink("Yogiyo") { _ -> "https://www.yogiyo.co.kr/" },
                ),
                flightStores = listOf(googleFlights("Seoul to Busan"), skyscanner),
                busStores = listOf(
                    MarketStoreLink("Kobus") { _ -> "https://www.kobus.co.kr/" },
                    MarketStoreLink("Korail KTX") { _ -> "https://www.letskorail.com/" },
                ),
                ridePlatforms = listOf(
                    MarketStoreLink("Kakao T") { _ -> "https://www.kakaomobility.com/" },
                    MarketStoreLink("Uber") { _ -> "https://m.uber.com/" },
                ),
            )

            "CN" -> CountryMarketConfig(
                countryCode = c,
                currencyHint = "CNY 1,200",
                defaultCityHint = "Shanghai China",
                shoppingStores = listOf(
                    MarketStoreLink("JD.com") { q -> "https://search.jd.com/Search?keyword=${enc(q)}" },
                    MarketStoreLink("Taobao") { q -> "https://s.taobao.com/search?q=${enc(q)}" },
                    MarketStoreLink("Alibaba") { q -> "https://www.alibaba.com/trade/search?SearchText=${enc(q)}" },
                    aliExpress,
                    googleShopping(name),
                ),
                foodDeliveryStores = listOf(
                    MarketStoreLink("Meituan") { _ -> "https://www.meituan.com/" },
                    MarketStoreLink("Ele.me") { _ -> "https://www.ele.me/" },
                ),
                flightStores = listOf(MarketStoreLink("Trip.com") { _ -> "https://www.trip.com/flights/" }, googleFlights("Beijing to Shanghai"), skyscanner),
                busStores = listOf(
                    MarketStoreLink("Trip.com Trains") { _ -> "https://www.trip.com/trains/" },
                ),
                ridePlatforms = listOf(
                    MarketStoreLink("DiDi") { _ -> "https://www.didiglobal.com/" },
                ),
            )

            "SG", "MY", "TH", "PH", "ID", "VN" -> CountryMarketConfig(
                countryCode = c,
                currencyHint = when (c) {
                    "SG" -> "SGD 180"
                    "MY" -> "MYR 650"
                    "TH" -> "THB 4,500"
                    "PH" -> "PHP 8,500"
                    "ID" -> "IDR 1,500,000"
                    else -> "VND 2,500,000"
                },
                defaultCityHint = name,
                shoppingStores = listOf(
                    MarketStoreLink("Shopee") { q -> "https://www.google.com/search?q=shopee+${enc(name)}+${enc(q)}" },
                    MarketStoreLink("Lazada") { q -> "https://www.google.com/search?q=lazada+${enc(name)}+${enc(q)}" },
                    aliExpress,
                    amazonLink(c),
                    googleShopping(name),
                ),
                foodDeliveryStores = listOf(
                    MarketStoreLink("GrabFood") { _ -> "https://food.grab.com/" },
                    MarketStoreLink("foodpanda") { _ -> "https://www.foodpanda.com/" },
                    MarketStoreLink("Gojek") { _ -> "https://www.gojek.com/" },
                ),
                flightStores = listOf(MarketStoreLink("AirAsia") { _ -> "https://www.airasia.com/" }, MarketStoreLink("Agoda") { _ -> "https://www.agoda.com/flights" }, googleFlights(name), skyscanner),
                busStores = listOf(
                    MarketStoreLink("12Go") { _ -> "https://12go.asia/" },
                    MarketStoreLink("RedBus") { _ -> "https://www.redbus.sg/" },
                ),
                ridePlatforms = listOf(
                    MarketStoreLink("Grab") { _ -> "https://www.grab.com/" },
                    MarketStoreLink("Gojek") { _ -> "https://www.gojek.com/" },
                    MarketStoreLink("inDrive") { _ -> "https://indrive.com/" },
                ),
            )

            "BD", "PK", "LK", "BT" -> CountryMarketConfig(
                countryCode = c,
                currencyHint = when (c) {
                    "BD" -> "BDT 15,000"
                    "PK" -> "PKR 35,000"
                    "LK" -> "LKR 45,000"
                    else -> "BTN 10,000"
                },
                defaultCityHint = name,
                shoppingStores = listOf(
                    MarketStoreLink("Daraz") { q -> "https://www.google.com/search?q=daraz+${enc(name)}+${enc(q)}" },
                    aliExpress,
                    amazonLink(c),
                    googleShopping(name),
                ),
                foodDeliveryStores = listOf(
                    MarketStoreLink("foodpanda") { _ -> "https://www.foodpanda.com/" },
                    MarketStoreLink("Pathao Food") { _ -> "https://pathao.com/" },
                    MarketStoreLink("Uber Eats") { q -> "https://www.ubereats.com/search?q=${encFood(q)}" },
                ),
                flightStores = listOf(googleFlights(name), skyscanner, bookingFlights),
                busStores = listOf(
                    MarketStoreLink("Shohoz") { _ -> "https://www.shohoz.com/" },
                    MarketStoreLink("Bookme") { _ -> "https://bookme.pk/" },
                    MarketStoreLink("Bus Search") { _ -> "https://www.google.com/search?q=online+bus+ticket+${enc(name)}" },
                ),
                ridePlatforms = listOf(
                    MarketStoreLink("Pathao") { _ -> "https://pathao.com/" },
                    MarketStoreLink("inDrive") { _ -> "https://indrive.com/" },
                    MarketStoreLink("Uber") { _ -> "https://m.uber.com/" },
                ),
            )

            "DE", "FR", "IT", "ES", "NL", "BE", "AT", "CH", "PL", "SE", "NO", "DK", "FI", "IE", "PT" -> CountryMarketConfig(
                countryCode = c,
                currencyHint = if (c == "CH") "CHF 180" else "EUR 180",
                defaultCityHint = name,
                shoppingStores = listOf(
                    amazonLink(c),
                    MarketStoreLink("Zalando") { q -> "https://www.google.com/search?q=zalando+${enc(name)}+${enc(q)}" },
                    ebay,
                    aliExpress,
                    googleShopping(name),
                ),
                foodDeliveryStores = listOf(
                    MarketStoreLink("Uber Eats") { q -> "https://www.ubereats.com/search?q=${encFood(q)}" },
                    MarketStoreLink("Wolt") { _ -> "https://wolt.com/" },
                    MarketStoreLink("Just Eat") { _ -> "https://www.just-eat.com/" },
                    MarketStoreLink("Glovo") { _ -> "https://glovoapp.com/" },
                ),
                flightStores = listOf(googleFlights(name), skyscanner, MarketStoreLink("Omio") { _ -> "https://www.omio.com/" }),
                busStores = listOf(
                    MarketStoreLink("FlixBus") { _ -> "https://www.flixbus.com/" },
                    MarketStoreLink("Omio") { _ -> "https://www.omio.com/" },
                    MarketStoreLink("Trainline") { _ -> "https://www.thetrainline.com/" },
                ),
                ridePlatforms = listOf(
                    MarketStoreLink("Bolt") { _ -> "https://bolt.eu/" },
                    MarketStoreLink("Uber") { _ -> "https://m.uber.com/" },
                    MarketStoreLink("FREE NOW") { _ -> "https://www.free-now.com/" },
                ),
            )

            "BR", "MX", "AR", "CO", "CL", "PE" -> CountryMarketConfig(
                countryCode = c,
                currencyHint = if (c == "BR") "BRL 650" else "USD 150",
                defaultCityHint = name,
                shoppingStores = listOf(
                    MarketStoreLink("Mercado Libre") { q -> "https://www.google.com/search?q=mercadolibre+${enc(name)}+${enc(q)}" },
                    amazonLink(c),
                    aliExpress,
                    googleShopping(name),
                ),
                foodDeliveryStores = listOf(
                    MarketStoreLink("Rappi") { _ -> "https://www.rappi.com/" },
                    MarketStoreLink("iFood") { _ -> "https://www.ifood.com.br/" },
                    MarketStoreLink("Uber Eats") { q -> "https://www.ubereats.com/search?q=${encFood(q)}" },
                ),
                flightStores = listOf(googleFlights(name), skyscanner, bookingFlights),
                busStores = listOf(
                    MarketStoreLink("Busbud") { _ -> "https://www.busbud.com/" },
                    MarketStoreLink("ClickBus") { _ -> "https://www.clickbus.com.br/" },
                ),
                ridePlatforms = listOf(
                    MarketStoreLink("Uber") { _ -> "https://m.uber.com/" },
                    MarketStoreLink("inDrive") { _ -> "https://indrive.com/" },
                    MarketStoreLink("DiDi") { _ -> "https://www.didiglobal.com/" },
                ),
            )

            "TR" -> CountryMarketConfig(
                countryCode = c,
                currencyHint = "TRY 3,500",
                defaultCityHint = "Istanbul Turkey",
                shoppingStores = listOf(
                    MarketStoreLink("Trendyol") { q -> "https://www.trendyol.com/sr?q=${enc(q)}" },
                    MarketStoreLink("Hepsiburada") { q -> "https://www.hepsiburada.com/ara?q=${enc(q)}" },
                    amazonLink(c),
                    googleShopping(name),
                ),
                foodDeliveryStores = listOf(
                    MarketStoreLink("Yemeksepeti") { _ -> "https://www.yemeksepeti.com/" },
                    MarketStoreLink("Getir") { _ -> "https://getir.com/" },
                    MarketStoreLink("Trendyol Go") { _ -> "https://www.trendyol.com/" },
                ),
                flightStores = listOf(MarketStoreLink("Turkish Airlines") { _ -> "https://www.turkishairlines.com/" }, googleFlights(name), skyscanner),
                busStores = listOf(
                    MarketStoreLink("Obilet") { _ -> "https://www.obilet.com/" },
                    MarketStoreLink("FlixBus") { _ -> "https://www.flixbus.com.tr/" },
                ),
                ridePlatforms = listOf(
                    MarketStoreLink("BiTaksi") { _ -> "https://www.bitaksi.com/" },
                    MarketStoreLink("Uber") { _ -> "https://m.uber.com/" },
                ),
            )

            "NG", "KE", "ZA", "EG", "GH", "MA" -> CountryMarketConfig(
                countryCode = c,
                currencyHint = if (c == "ZA") "ZAR 2,500" else "USD 120",
                defaultCityHint = name,
                shoppingStores = listOf(
                    MarketStoreLink("Jumia") { q -> "https://www.google.com/search?q=jumia+${enc(name)}+${enc(q)}" },
                    MarketStoreLink("Takealot") { q -> "https://www.takealot.com/all?_sb=1&_r=1&qsearch=${enc(q)}" },
                    amazonLink(c),
                    aliExpress,
                    googleShopping(name),
                ),
                foodDeliveryStores = listOf(
                    MarketStoreLink("Glovo") { _ -> "https://glovoapp.com/" },
                    MarketStoreLink("Uber Eats") { q -> "https://www.ubereats.com/search?q=${encFood(q)}" },
                    MarketStoreLink("Bolt Food") { _ -> "https://food.bolt.eu/" },
                ),
                flightStores = listOf(googleFlights(name), skyscanner, bookingFlights),
                busStores = listOf(
                    MarketStoreLink("Busbud") { _ -> "https://www.busbud.com/" },
                    MarketStoreLink("Bus Search") { _ -> "https://www.google.com/search?q=bus+tickets+${enc(name)}" },
                ),
                ridePlatforms = listOf(
                    MarketStoreLink("Bolt") { _ -> "https://bolt.eu/" },
                    MarketStoreLink("Uber") { _ -> "https://m.uber.com/" },
                    MarketStoreLink("inDrive") { _ -> "https://indrive.com/" },
                ),
            )

            else -> CountryMarketConfig(
                countryCode = c,
                currencyHint = "USD 100",
                defaultCityHint = name,
                shoppingStores = listOf(
                    MarketStoreLink("Local Shops") { q -> "https://www.google.com/search?tbm=shop&q=${enc(q)}+in+${enc(name, "")}" },
                    amazonLink(c),
                    ebay,
                    aliExpress,
                    MarketStoreLink("Shein") { q -> "https://www.shein.com/pdsearch/${enc(q)}/" },
                ),
                foodDeliveryStores = listOf(
                    MarketStoreLink("Uber Eats") { q -> "https://www.ubereats.com/search?q=${encFood(q)}" },
                    MarketStoreLink("Local Food") { q -> "https://www.google.com/maps/search/${encFood(q)}+delivery+${enc(name, "")}" },
                    MarketStoreLink("Glovo") { _ -> "https://glovoapp.com/" },
                    MarketStoreLink("Wolt") { _ -> "https://wolt.com/" },
                ),
                flightStores = listOf(googleFlights(name), skyscanner, bookingFlights),
                busStores = listOf(
                    MarketStoreLink("Busbud") { _ -> "https://www.busbud.com/" },
                    MarketStoreLink("Rome2Rio") { _ -> "https://www.rome2rio.com/" },
                    MarketStoreLink("Local Transit") { _ -> "https://www.google.com/search?q=bus+ticket+${enc(name)}" },
                ),
                ridePlatforms = listOf(
                    MarketStoreLink("Uber") { _ -> "https://m.uber.com/" },
                    MarketStoreLink("inDrive") { _ -> "https://indrive.com/" },
                    MarketStoreLink("Bolt") { _ -> "https://bolt.eu/" },
                ),
            )
        }
    }
}
