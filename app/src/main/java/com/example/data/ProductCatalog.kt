package com.example.data

import androidx.annotation.DrawableRes
import com.example.R
import com.example.model.Product
import com.example.model.ProductCategory

object ProductCatalog {

    val products: List<Product> = listOf(
        Product(
            id = "solstice_camel_trench",
            title = "Solstice Wool Trench",
            subtitle = "Double-Faced Italian Virgin Wool",
            category = ProductCategory.OUTERWEAR,
            priceCents = 89000L,
            originalPriceCents = 105000L,
            rating = 4.9,
            reviewCount = 128,
            imageKey = "img_prod_trench",
            description = "Tailored in Milan from brushed virgin wool with hand-finished seams, storm lapels, and a fluid belted silhouette designed to layer effortlessly over fine knitwear.",
            craftsmanshipNotes = listOf(
                "100% RWS-certified Italian virgin wool",
                "Horn buttons & tonal jacquard half-lining",
                "Hand-stitched belt loops and storm flap"
            ),
            sizes = listOf("XS", "S", "M", "L"),
            colors = listOf("Warm Camel", "Espresso", "Oatmeal"),
            badge = "ATELIER EDIT",
            featured = true
        ),
        Product(
            id = "monolith_leather_tote",
            title = "Monolith Architectural Tote",
            subtitle = "Full-Grain Tuscan Vegetable Leather",
            category = ProductCategory.LEATHER,
            priceCents = 64000L,
            rating = 4.9,
            reviewCount = 94,
            imageKey = "img_prod_tote",
            description = "Structured everyday carryall crafted from supple pebble-grain Tuscan leather with solid brushed-brass turn-lock hardware and a suede-lined 14-inch laptop sleeve.",
            craftsmanshipNotes = listOf(
                "Vegetable-tanned full-grain Tuscan calfskin",
                "Solid brushed-brass hardware & protective feet",
                "Interior zip pocket and suede divider"
            ),
            sizes = listOf("One Size"),
            colors = listOf("Cognac", "Espresso", "Sandstone"),
            badge = "BESTSELLER",
            featured = true
        ),
        Product(
            id = "chronos_champagne_watch",
            title = "Aurelia Automatic 38mm",
            subtitle = "Brushed Champagne Gold · Sapphire",
            category = ProductCategory.TIMEPIECES,
            priceCents = 78000L,
            originalPriceCents = 89000L,
            rating = 5.0,
            reviewCount = 67,
            imageKey = "img_prod_watch",
            description = "Ultra-thin mechanical dress watch featuring a sunray ivory dial, domed anti-reflective sapphire crystal, and hand-stitched dark espresso Italian calfskin strap.",
            craftsmanshipNotes = listOf(
                "28,800 vph automatic movement · 42h reserve",
                "316L brushed gold-PVD steel case (5 ATM)",
                "Quick-release espresso calfskin strap"
            ),
            sizes = listOf("38mm", "41mm"),
            colors = listOf("Champagne Gold", "Brushed Silver"),
            badge = "LIMITED",
            featured = true
        ),
        Product(
            id = "alps_cashmere_crew",
            title = "Alps Ribbed Cashmere Knit",
            subtitle = "12-Gauge Grade-A Mongolian Cashmere",
            category = ProductCategory.OUTERWEAR,
            priceCents = 34000L,
            rating = 4.8,
            reviewCount = 152,
            imageKey = "img_prod_sweater",
            description = "Cloud-soft relaxed crewneck spun from long-staple Mongolian cashmere with architectural drop shoulders and fine ribbed cuffs for year-round layering.",
            craftsmanshipNotes = listOf(
                "100% Grade-A inner Mongolian cashmere",
                "Zero-waste whole-garment knit construction",
                "Pre-washed for lasting loft and softness"
            ),
            sizes = listOf("XS", "S", "M", "L", "XL"),
            colors = listOf("Ivory", "Camel", "Charcoal"),
            badge = "NEW SEASON",
            featured = false
        ),
        Product(
            id = "atelier_double_overcoat",
            title = "Palazzo Double-Breasted Coat",
            subtitle = "Cashmere-Blend Tailored Overcoat",
            category = ProductCategory.OUTERWEAR,
            priceCents = 96000L,
            rating = 4.9,
            reviewCount = 41,
            imageKey = "img_prod_overcoat",
            description = "Clean architectural lines meet classic Savile Row structure in this peak-lapel cashmere-blend overcoat cut for poised movement from morning commute to evening.",
            craftsmanshipNotes = listOf(
                "80% Virgin Wool, 20% Cashmere",
                "Bemberg cupro breathable full lining",
                "Internal passport & tailored welt pockets"
            ),
            sizes = listOf("S", "M", "L", "XL"),
            colors = listOf("Camel", "Midnight Espresso"),
            featured = false
        ),
        Product(
            id = "riviera_acetate_frames",
            title = "Riviera Tortoise Sunglasses",
            subtitle = "Hand-Polished Japanese Acetate",
            category = ProductCategory.TIMEPIECES,
            priceCents = 22500L,
            rating = 4.8,
            reviewCount = 113,
            imageKey = "img_prod_eyewear",
            description = "Sculpted keyhole-bridge frames milled from cured Japanese cellulose acetate and fitted with Carl Zeiss polarized olive-tint lenses offering 100% UVA/UVB clarity.",
            craftsmanshipNotes = listOf(
                "8mm cured Takiron acetate frame",
                "Five-barrel titanium rivet hinges",
                "Zeiss CR-39 polarized sun lenses"
            ),
            sizes = listOf("49-21-145"),
            colors = listOf("Warm Tortoise", "Obsidian"),
            badge = "ESSENTIAL",
            featured = false
        ),
        Product(
            id = "valencia_slim_cardholder",
            title = "Valencia Snap Cardholder",
            subtitle = "Espresso Calfskin · Brass Stud",
            category = ProductCategory.LEATHER,
            priceCents = 14500L,
            rating = 4.7,
            reviewCount = 204,
            imageKey = "img_prod_wallet",
            description = "Pocket-slim leather organizer holding up to 8 cards and folded bills, secured with an artisan brass snap tab and hand-painted beveled edges.",
            craftsmanshipNotes = listOf(
                "Supple aniline-dyed calfskin",
                "RFID-shielded central bill compartment",
                "Edge-painted by hand in 4 coats"
            ),
            sizes = listOf("One Size"),
            colors = listOf("Espresso", "Cognac"),
            featured = false
        ),
        Product(
            id = "travertine_amphora_vessel",
            title = "Sculpted Stoneware Vessel",
            subtitle = "Hand-Thrown Matte Limestone Clay",
            category = ProductCategory.OBJECTS,
            priceCents = 18500L,
            rating = 4.9,
            reviewCount = 58,
            imageKey = "img_prod_ceramic",
            description = "Organic asymmetric ceramic vessel thrown in small batches and finished in a tactile raw travertine glaze. Designed to anchor sunlit consoles and dining tables.",
            craftsmanshipNotes = listOf(
                "High-fired raw speckled stoneware",
                "Watertight glazed interior for fresh stems",
                "Numbered artisan studio stamp on base"
            ),
            sizes = listOf("26cm Tall"),
            colors = listOf("Travertine Matte", "Warm Chalk"),
            badge = "SMALL BATCH",
            featured = true
        ),
        Product(
            id = "atelier_duet_set",
            title = "Atelier Coat & Knit Set",
            subtitle = "Curated Two-Piece Capsule",
            category = ProductCategory.OUTERWEAR,
            priceCents = 112000L,
            originalPriceCents = 123000L,
            rating = 5.0,
            reviewCount = 33,
            imageKey = "img_prod_outerwear",
            description = "Our signature Autumn/Winter pairing combining the Solstice Wool Trench and Alps Cashmere Crewneck at an exclusive curated capsule value.",
            craftsmanshipNotes = listOf(
                "Includes both Trench Coat & Cashmere Crew",
                "Complimentary cedar hanger & garment bag",
                "Color-matched warm neutral palette"
            ),
            sizes = listOf("XS", "S", "M", "L"),
            colors = listOf("Camel & Ivory"),
            badge = "CAPSULE SET",
            featured = false
        ),
        Product(
            id = "heritage_leather_duo",
            title = "Tuscan Leather Travel Duo",
            subtitle = "Monolith Tote + Valencia Cardholder",
            category = ProductCategory.LEATHER,
            priceCents = 73500L,
            originalPriceCents = 78500L,
            rating = 4.9,
            reviewCount = 47,
            imageKey = "img_prod_leather",
            description = "Coordinated leather travel pairing featuring the Monolith Tote in Cognac alongside the slim Espresso Valencia Cardholder, gift-boxed in linen.",
            craftsmanshipNotes = listOf(
                "Matching brushed-brass hardware",
                "Includes cotton dust bag & care balm",
                "Gift-ready embossed linen presentation box"
            ),
            sizes = listOf("One Size"),
            colors = listOf("Cognac & Espresso"),
            featured = false
        )
    )

    fun findById(productId: String): Product? = products.firstOrNull { it.id == productId }

    @DrawableRes
    fun resolveProductDrawable(imageKey: String): Int = when (imageKey) {
        "img_prod_trench" -> R.drawable.img_prod_trench
        "img_prod_sweater" -> R.drawable.img_prod_sweater
        "img_prod_overcoat" -> R.drawable.img_prod_overcoat
        "img_prod_tote" -> R.drawable.img_prod_tote
        "img_prod_wallet" -> R.drawable.img_prod_wallet
        "img_prod_watch" -> R.drawable.img_prod_watch
        "img_prod_eyewear" -> R.drawable.img_prod_eyewear
        "img_prod_ceramic" -> R.drawable.img_prod_ceramic
        "img_prod_outerwear" -> R.drawable.img_prod_outerwear
        "img_prod_leather" -> R.drawable.img_prod_leather
        "img_prod_timepiece" -> R.drawable.img_prod_timepiece
        else -> R.drawable.img_hero_banner
    }

    fun reviewsForProduct(productId: String): List<com.example.model.ProductReview> = listOf(
        com.example.model.ProductReview(
            id = "${productId}_rev_1",
            author = "Nadia K.",
            rating = 5,
            title = "Exceptional tailoring and finish",
            comment = "The fabric drape and attention to hardware detail exceeded expectations. Packaging arrived in a linen dust bag.",
            verifiedDate = "2 weeks ago"
        ),
        com.example.model.ProductReview(
            id = "${productId}_rev_2",
            author = "Tariq H.",
            rating = 5,
            title = "Worth every penny",
            comment = "Feels timeless right out of the box. True to size and remarkably comfortable for daily wear.",
            verifiedDate = "1 month ago"
        ),
        com.example.model.ProductReview(
            id = "${productId}_rev_3",
            author = "Elena M.",
            rating = 4,
            title = "Understated quiet luxury",
            comment = "Warm neutral tone pairs effortlessly with everything in my wardrobe.",
            verifiedDate = "1 month ago"
        )
    )

    val sizeGuideRows: List<Triple<String, String, String>> = listOf(
        Triple("XS", "82–86 cm / 32–34\"", "64–68 cm / 25–27\""),
        Triple("S", "88–92 cm / 35–36\"", "70–74 cm / 28–29\""),
        Triple("M", "94–98 cm / 37–39\"", "76–80 cm / 30–31\""),
        Triple("L", "100–106 cm / 39–42\"", "82–88 cm / 32–35\""),
        Triple("XL", "108–114 cm / 43–45\"", "90–96 cm / 35–38\"")
    )
}
