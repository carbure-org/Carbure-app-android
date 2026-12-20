package org.carbure.app.shared

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsBike
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.HelpCenter
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BakeryDining
import androidx.compose.material.icons.filled.BeachAccess
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.ChildFriendly
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Euro
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.House
import androidx.compose.material.icons.filled.Icecream
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Laptop
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocalAtm
import androidx.compose.material.icons.filled.LocalBar
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalDining
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.LocalGroceryStore
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocalParking
import androidx.compose.material.icons.filled.LocalPharmacy
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LunchDining
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Park
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PedalBike
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhoneIphone
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Pool
import androidx.compose.material.icons.filled.QuestionMark
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Recycling
import androidx.compose.material.icons.filled.Redeem
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.ShoppingBasket
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.SportsBasketball
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.SportsTennis
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SyncAlt
import androidx.compose.material.icons.filled.TakeoutDining
import androidx.compose.material.icons.filled.TheaterComedy
import androidx.compose.material.icons.filled.Toll
import androidx.compose.material.icons.filled.Train
import androidx.compose.material.icons.filled.Tram
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Umbrella
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WineBar
import androidx.compose.material.icons.filled.Work
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Maps the icon names stored on the server to Material icons: Material names (snake_case,
 * used by the web portal and the insights), or SF Symbol names of categories created on iOS.
 *
 * Lookup order: the Material name, the exact SF Symbol name, then the name stripped of its style suffixes
 * (`.fill`, `.circle`...), then its first component, then [Icons.Filled.Star].
 */
object CategoryIcons {

    private val styleSuffixes = listOf(".fill", ".circle", ".square", ".rectangle", ".badge", ".slash")

    private val symbols: Map<String, ImageVector> = mapOf(
        "star" to Icons.Filled.Star,
        "questionmark" to Icons.Filled.QuestionMark,
        "cart" to Icons.Filled.ShoppingCart,
        "basket" to Icons.Filled.LocalGroceryStore,
        "bag" to Icons.Filled.ShoppingBag,
        "storefront" to Icons.Filled.Store,
        "takeoutbag.and.cup.and.straw" to Icons.Filled.TakeoutDining,
        "takeoutbag" to Icons.Filled.TakeoutDining,
        "fork.knife" to Icons.Filled.Restaurant,
        "cup.and.saucer" to Icons.Filled.LocalCafe,
        "mug" to Icons.Filled.LocalCafe,
        "wineglass" to Icons.Filled.WineBar,
        "birthday.cake" to Icons.Filled.Cake,
        "carrot" to Icons.Filled.LocalGroceryStore,
        "popcorn" to Icons.Filled.Movie,
        "car" to Icons.Filled.DirectionsCar,
        "car.2" to Icons.Filled.DirectionsCar,
        "fuelpump" to Icons.Filled.LocalGasStation,
        "bolt.car" to Icons.Filled.Bolt,
        "parkingsign" to Icons.Filled.LocalParking,
        "bus" to Icons.Filled.DirectionsBus,
        "tram" to Icons.Filled.Tram,
        "train.side.front.car" to Icons.Filled.Train,
        "airplane" to Icons.Filled.Flight,
        "bicycle" to Icons.AutoMirrored.Filled.DirectionsBike,
        "box.truck" to Icons.Filled.LocalShipping,
        "shippingbox" to Icons.Filled.Inventory2,
        "road.lanes" to Icons.Filled.Toll,
        "house" to Icons.Filled.Home,
        "building" to Icons.Filled.Apartment,
        "building.2" to Icons.Filled.Apartment,
        "building.columns" to Icons.Filled.AccountBalance,
        "bed.double" to Icons.Filled.Hotel,
        "key" to Icons.Filled.Key,
        "hammer" to Icons.Filled.Handyman,
        "wrench" to Icons.Filled.Build,
        "wrench.and.screwdriver" to Icons.Filled.Handyman,
        "paintbrush" to Icons.Filled.Brush,
        "lightbulb" to Icons.Filled.Lightbulb,
        "bolt" to Icons.Filled.Bolt,
        "flame" to Icons.Filled.LocalFireDepartment,
        "drop" to Icons.Filled.WaterDrop,
        "wifi" to Icons.Filled.Wifi,
        "phone" to Icons.Filled.Phone,
        "iphone" to Icons.Filled.PhoneIphone,
        "candybarphone" to Icons.Filled.Smartphone,
        "desktopcomputer" to Icons.Filled.Computer,
        "laptopcomputer" to Icons.Filled.Laptop,
        "tv" to Icons.Filled.Tv,
        "headphones" to Icons.Filled.Headphones,
        "icloud" to Icons.Filled.Cloud,
        "cloud" to Icons.Filled.Cloud,
        "gamecontroller" to Icons.Filled.SportsEsports,
        "film" to Icons.Filled.Movie,
        "music.note" to Icons.Filled.MusicNote,
        "music.note.list" to Icons.Filled.MusicNote,
        "theatermasks" to Icons.Filled.TheaterComedy,
        "ticket" to Icons.Filled.ConfirmationNumber,
        "book" to Icons.Filled.Book,
        "books.vertical" to Icons.Filled.Book,
        "newspaper" to Icons.Filled.Newspaper,
        "camera" to Icons.Filled.CameraAlt,
        "party.popper" to Icons.Filled.Celebration,
        "gift" to Icons.Filled.Redeem,
        "sparkles" to Icons.Filled.AutoAwesome,
        "wand.and.stars" to Icons.Filled.AutoAwesome,
        "heart" to Icons.Filled.Favorite,
        "cross" to Icons.Filled.LocalHospital,
        "cross.case" to Icons.Filled.MedicalServices,
        "stethoscope" to Icons.Filled.MedicalServices,
        "pills" to Icons.Filled.LocalPharmacy,
        "bandage" to Icons.Filled.LocalHospital,
        "eyeglasses" to Icons.Filled.Visibility,
        "scissors" to Icons.Filled.ContentCut,
        "comb" to Icons.Filled.ContentCut,
        "leaf" to Icons.Filled.Spa,
        "tree" to Icons.Filled.Park,
        "pawprint" to Icons.Filled.Pets,
        "dog" to Icons.Filled.Pets,
        "cat" to Icons.Filled.Pets,
        "tshirt" to Icons.Filled.Checkroom,
        "shoe" to Icons.Filled.Checkroom,
        "figure.run" to Icons.AutoMirrored.Filled.DirectionsRun,
        "figure.walk" to Icons.AutoMirrored.Filled.DirectionsRun,
        "dumbbell" to Icons.Filled.FitnessCenter,
        "sportscourt" to Icons.Filled.SportsSoccer,
        "soccerball" to Icons.Filled.SportsSoccer,
        "basketball" to Icons.Filled.SportsBasketball,
        "tennis.racket" to Icons.Filled.SportsTennis,
        "figure.pool.swim" to Icons.Filled.Pool,
        "beach.umbrella" to Icons.Filled.BeachAccess,
        "sun.max" to Icons.Filled.BeachAccess,
        "umbrella" to Icons.Filled.Umbrella,
        "shield" to Icons.Filled.Security,
        "lock.shield" to Icons.Filled.Security,
        "graduationcap" to Icons.Filled.School,
        "backpack" to Icons.Filled.School,
        "person" to Icons.Filled.Person,
        "person.2" to Icons.Filled.People,
        "person.3" to Icons.Filled.People,
        "figure.2.and.child.holdinghands" to Icons.Filled.People,
        "figure.and.child.holdinghands" to Icons.Filled.ChildCare,
        "figure.child" to Icons.Filled.ChildCare,
        "stroller" to Icons.Filled.ChildFriendly,
        "teddybear" to Icons.Filled.ChildCare,
        "briefcase" to Icons.Filled.BusinessCenter,
        "case" to Icons.Filled.Work,
        "creditcard" to Icons.Filled.CreditCard,
        "banknote" to Icons.Filled.Payments,
        "eurosign" to Icons.Filled.Euro,
        "dollarsign" to Icons.Filled.AttachMoney,
        "chart.line.uptrend.xyaxis" to Icons.AutoMirrored.Filled.TrendingUp,
        "chart.bar" to Icons.AutoMirrored.Filled.TrendingUp,
        "percent" to Icons.Filled.Percent,
        "arrow.left.arrow.right" to Icons.Filled.SwapHoriz,
        "arrow.triangle.2.circlepath" to Icons.Filled.SwapHoriz,
        "doc" to Icons.Filled.Description,
        "doc.text" to Icons.Filled.Description,
        "list.bullet.rectangle" to Icons.Filled.Receipt,
        "envelope" to Icons.Filled.Mail,
        "building.columns.circle" to Icons.Filled.AccountBalance,
        "dollarsign.circle" to Icons.Filled.AttachMoney,
        "piggybank" to Icons.Filled.Savings,
        "giftcard" to Icons.Filled.Redeem,
        "trash" to Icons.Filled.Recycling,
        "hand.raised" to Icons.Filled.Gavel,
        "flag" to Icons.Filled.Flag,
        "fork.knife.circle" to Icons.Filled.Restaurant,
        "carrot.fill" to Icons.Filled.LocalGroceryStore,
        "takeoutbag.and.cup" to Icons.Filled.LunchDining,
        "birthday" to Icons.Filled.Cake,
        "snowflake" to Icons.Filled.Icecream,
        "square.grid.2x2" to Icons.Filled.Category,
    )

    private val materialIcons: Map<String, ImageVector> = mapOf(
        "restaurant" to Icons.Filled.Restaurant,
        "local_dining" to Icons.Filled.LocalDining,
        "lunch_dining" to Icons.Filled.LunchDining,
        "shopping_cart" to Icons.Filled.ShoppingCart,
        "shopping_basket" to Icons.Filled.ShoppingBasket,
        "shopping_bag" to Icons.Filled.ShoppingBag,
        "storefront" to Icons.Filled.Storefront,
        "bakery_dining" to Icons.Filled.BakeryDining,
        "local_cafe" to Icons.Filled.LocalCafe,
        "home" to Icons.Filled.Home,
        "house" to Icons.Filled.House,
        "apartment" to Icons.Filled.Apartment,
        "bolt" to Icons.Filled.Bolt,
        "water_drop" to Icons.Filled.WaterDrop,
        "wifi" to Icons.Filled.Wifi,
        "local_fire_department" to Icons.Filled.LocalFireDepartment,
        "verified_user" to Icons.Filled.VerifiedUser,
        "shield" to Icons.Filled.Shield,
        "directions_car" to Icons.Filled.DirectionsCar,
        "local_gas_station" to Icons.Filled.LocalGasStation,
        "train" to Icons.Filled.Train,
        "tram" to Icons.Filled.Tram,
        "directions_bus" to Icons.Filled.DirectionsBus,
        "pedal_bike" to Icons.Filled.PedalBike,
        "local_parking" to Icons.Filled.LocalParking,
        "flight" to Icons.Filled.Flight,
        "local_hospital" to Icons.Filled.LocalHospital,
        "medical_services" to Icons.Filled.MedicalServices,
        "medication" to Icons.Filled.Medication,
        "favorite" to Icons.Filled.Favorite,
        "sports_esports" to Icons.Filled.SportsEsports,
        "subscriptions" to Icons.Filled.Subscriptions,
        "theater_comedy" to Icons.Filled.TheaterComedy,
        "movie" to Icons.Filled.Movie,
        "music_note" to Icons.Filled.MusicNote,
        "tv" to Icons.Filled.Tv,
        "child_care" to Icons.Filled.ChildCare,
        "family_restroom" to Icons.Filled.FamilyRestroom,
        "account_balance" to Icons.Filled.AccountBalance,
        "account_balance_wallet" to Icons.Filled.AccountBalanceWallet,
        "local_atm" to Icons.Filled.LocalAtm,
        "payments" to Icons.Filled.Payments,
        "attach_money" to Icons.Filled.AttachMoney,
        "euro" to Icons.Filled.Euro,
        "credit_card" to Icons.Filled.CreditCard,
        "currency_exchange" to Icons.Filled.CurrencyExchange,
        "swap_horiz" to Icons.Filled.SwapHoriz,
        "sync_alt" to Icons.Filled.SyncAlt,
        "work" to Icons.Filled.Work,
        "savings" to Icons.Filled.Savings,
        "trending_up" to Icons.AutoMirrored.Filled.TrendingUp,
        "trending_down" to Icons.AutoMirrored.Filled.TrendingDown,
        "show_chart" to Icons.AutoMirrored.Filled.ShowChart,
        "analytics" to Icons.Filled.Analytics,
        "pie_chart" to Icons.Filled.PieChart,
        "receipt_long" to Icons.AutoMirrored.Filled.ReceiptLong,
        "health_and_safety" to Icons.Filled.HealthAndSafety,
        "warning" to Icons.Filled.Warning,
        "checkroom" to Icons.Filled.Checkroom,
        "school" to Icons.Filled.School,
        "menu_book" to Icons.AutoMirrored.Filled.MenuBook,
        "pets" to Icons.Filled.Pets,
        "build" to Icons.Filled.Build,
        "handyman" to Icons.Filled.Handyman,
        "construction" to Icons.Filled.Construction,
        "card_giftcard" to Icons.Filled.CardGiftcard,
        "celebration" to Icons.Filled.Celebration,
        "park" to Icons.Filled.Park,
        "eco" to Icons.Filled.Eco,
        "phone" to Icons.Filled.Phone,
        "smartphone" to Icons.Filled.Smartphone,
        "computer" to Icons.Filled.Computer,
        "laptop" to Icons.Filled.Laptop,
        "mail" to Icons.Filled.Mail,
        "settings" to Icons.Filled.Settings,
        "star" to Icons.Filled.Star,
        "person" to Icons.Filled.Person,
        "group" to Icons.Filled.Group,
        "groups" to Icons.Filled.Groups,
        "fitness_center" to Icons.Filled.FitnessCenter,
        "content_cut" to Icons.Filled.ContentCut,
        "umbrella" to Icons.Filled.Umbrella,
        "percent" to Icons.Filled.Percent,
        "help_center" to Icons.AutoMirrored.Filled.HelpCenter,
        "category" to Icons.Filled.Category,
    )

    /** Icon of a category or insight from its server-side name, in the lookup order above. */
    fun forSymbol(name: String): ImageVector {
        materialIcons[name]?.let { return it }
        symbols[name]?.let { return it }
        val stripped = strip(name)
        symbols[stripped]?.let { return it }
        symbols[stripped.substringBefore('.')]?.let { return it }
        return Icons.Filled.Star
    }

    private fun strip(name: String): String {
        var result = name
        var changed = true
        while (changed) {
            changed = false
            for (suffix in styleSuffixes) {
                if (result.endsWith(suffix)) {
                    result = result.removeSuffix(suffix)
                    changed = true
                }
            }
        }
        return result
    }
}
