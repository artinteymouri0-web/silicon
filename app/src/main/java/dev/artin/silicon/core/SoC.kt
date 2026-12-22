package dev.artin.silicon.core

import java.util.Locale

enum class SocBrand { SNAPDRAGON, DIMENSITY, EXYNOS, TENSOR, KIRIN, GENERIC }

data class SocProfile(
    /** e.g. "Snapdragon 7+ Gen 3" */
    val marketingName: String,
    /** Laser-etched brand line on the 3D die, e.g. "SNAPDRAGON" */
    val dieBrand: String,
    /** e.g. "7+ Gen 3" */
    val dieModel: String,
    /** e.g. "Qualcomm" */
    val vendor: String,
    val gpuName: String?,
    val nodeNm: Int?,
    val year: Int?,
    val brand: SocBrand,
    val known: Boolean,
    /** The raw identifier reported by the platform, e.g. "SM7675" */
    val socModel: String,
)

private data class SocEntry(
    val keys: List<String>,
    val marketing: String,
    val brand: SocBrand,
    val vendor: String,
    val gpu: String?,
    val nodeNm: Int?,
    val year: Int?,
)

/**
 * Curated map of SoC identifiers to public marketing names. Only well-established
 * parts are listed; anything unknown falls back to the raw platform identifier,
 * which is always shown next to the marketing name.
 */
object SocDatabase {

    private val entries: List<SocEntry> = listOf(
        // ── Qualcomm Snapdragon ──────────────────────────────────────────────
        SocEntry(listOf("SM8750"), "Snapdragon 8 Elite", SocBrand.SNAPDRAGON, "Qualcomm", "Adreno 830", 3, 2024),
        SocEntry(listOf("SM8650"), "Snapdragon 8 Gen 3", SocBrand.SNAPDRAGON, "Qualcomm", "Adreno 750", 4, 2023),
        SocEntry(listOf("SM8550"), "Snapdragon 8 Gen 2", SocBrand.SNAPDRAGON, "Qualcomm", "Adreno 740", 4, 2022),
        SocEntry(listOf("SM8475"), "Snapdragon 8+ Gen 1", SocBrand.SNAPDRAGON, "Qualcomm", "Adreno 730", 4, 2022),
        SocEntry(listOf("SM8450"), "Snapdragon 8 Gen 1", SocBrand.SNAPDRAGON, "Qualcomm", "Adreno 730", 4, 2021),
        SocEntry(listOf("SM8635"), "Snapdragon 8s Gen 3", SocBrand.SNAPDRAGON, "Qualcomm", "Adreno 735", 4, 2024),
        SocEntry(listOf("SM7675"), "Snapdragon 7+ Gen 3", SocBrand.SNAPDRAGON, "Qualcomm", "Adreno 732", 4, 2024),
        SocEntry(listOf("SM7550"), "Snapdragon 7 Gen 3", SocBrand.SNAPDRAGON, "Qualcomm", "Adreno 720", 4, 2023),
        SocEntry(listOf("SM7475"), "Snapdragon 7+ Gen 2", SocBrand.SNAPDRAGON, "Qualcomm", "Adreno 725", 4, 2023),
        SocEntry(listOf("SM7325"), "Snapdragon 778G", SocBrand.SNAPDRAGON, "Qualcomm", "Adreno 642L", 6, 2021),
        SocEntry(listOf("SM6375"), "Snapdragon 695", SocBrand.SNAPDRAGON, "Qualcomm", "Adreno 619", 6, 2021),
        SocEntry(listOf("SM6225"), "Snapdragon 680", SocBrand.SNAPDRAGON, "Qualcomm", "Adreno 610", 6, 2021),
        SocEntry(listOf("SM6125"), "Snapdragon 665", SocBrand.SNAPDRAGON, "Qualcomm", "Adreno 610", 11, 2019),
        SocEntry(listOf("SM4250"), "Snapdragon 460", SocBrand.SNAPDRAGON, "Qualcomm", "Adreno 610", 11, 2020),
        SocEntry(listOf("SM8250-AC"), "Snapdragon 870", SocBrand.SNAPDRAGON, "Qualcomm", "Adreno 650", 7, 2021),
        SocEntry(listOf("SM8250-AB"), "Snapdragon 865+", SocBrand.SNAPDRAGON, "Qualcomm", "Adreno 650", 7, 2020),
        SocEntry(listOf("SM8250"), "Snapdragon 865", SocBrand.SNAPDRAGON, "Qualcomm", "Adreno 650", 7, 2020),
        SocEntry(listOf("SM8150-AC"), "Snapdragon 855+", SocBrand.SNAPDRAGON, "Qualcomm", "Adreno 640", 7, 2019),
        SocEntry(listOf("SM8150"), "Snapdragon 855", SocBrand.SNAPDRAGON, "Qualcomm", "Adreno 640", 7, 2018),
        SocEntry(listOf("SM7150-AB"), "Snapdragon 730G", SocBrand.SNAPDRAGON, "Qualcomm", "Adreno 618", 8, 2019),
        SocEntry(listOf("SM7150"), "Snapdragon 730", SocBrand.SNAPDRAGON, "Qualcomm", "Adreno 618", 8, 2019),
        SocEntry(listOf("SM7125"), "Snapdragon 720G", SocBrand.SNAPDRAGON, "Qualcomm", "Adreno 618", 8, 2020),

        // ── MediaTek Dimensity ───────────────────────────────────────────────
        SocEntry(listOf("MT6991"), "Dimensity 9400", SocBrand.DIMENSITY, "MediaTek", "Immortalis-G925 MC12", 3, 2024),
        SocEntry(listOf("MT6989"), "Dimensity 9300", SocBrand.DIMENSITY, "MediaTek", "Immortalis-G720 MC12", 4, 2023),
        SocEntry(listOf("MT6985"), "Dimensity 9200", SocBrand.DIMENSITY, "MediaTek", "Immortalis-G715 MC11", 4, 2022),
        SocEntry(listOf("MT6983"), "Dimensity 9000", SocBrand.DIMENSITY, "MediaTek", "Mali-G710 MC10", 4, 2021),
        SocEntry(listOf("MT6897"), "Dimensity 8300", SocBrand.DIMENSITY, "MediaTek", "Mali-G615 MC6", 4, 2023),
        SocEntry(listOf("MT6893"), "Dimensity 1200", SocBrand.DIMENSITY, "MediaTek", "Mali-G77 MC9", 6, 2021),
        SocEntry(listOf("MT6877"), "Dimensity 900", SocBrand.DIMENSITY, "MediaTek", "Mali-G68 MC4", 6, 2021),
        SocEntry(listOf("MT6833"), "Dimensity 700", SocBrand.DIMENSITY, "MediaTek", "Mali-G57 MC2", 7, 2020),
        SocEntry(listOf("MT6789"), "Helio G99", SocBrand.GENERIC, "MediaTek", "Mali-G57 MC2", 6, 2022),

        // ── Samsung Exynos ───────────────────────────────────────────────────
        SocEntry(listOf("S5E9945"), "Exynos 2400", SocBrand.EXYNOS, "Samsung", "Xclipse 940", 4, 2024),
        SocEntry(listOf("S5E9925"), "Exynos 2200", SocBrand.EXYNOS, "Samsung", "Xclipse 920", 4, 2022),
        SocEntry(listOf("S5E8845"), "Exynos 1580", SocBrand.EXYNOS, "Samsung", "Xclipse 540", 4, 2024),
        SocEntry(listOf("S5E8835"), "Exynos 1480", SocBrand.EXYNOS, "Samsung", "Xclipse 530", 4, 2024),

        // ── Google Tensor ────────────────────────────────────────────────────
        SocEntry(listOf("ZUMA", "TENSOR G3"), "Tensor G3", SocBrand.TENSOR, "Google", "Mali-G715 MP7", 4, 2023),
        SocEntry(listOf("ZUMPRO", "ZUMAPRO", "TENSOR G4"), "Tensor G4", SocBrand.TENSOR, "Google", "Mali-G715 MP7", 4, 2024),
        SocEntry(listOf("GS201", "CLOUDRIPPER"), "Tensor G2", SocBrand.TENSOR, "Google", "Mali-G710 MP7", 4, 2022),
        SocEntry(listOf("GS101", "WHITECHAPEL"), "Tensor G1", SocBrand.TENSOR, "Google", "Mali-G78 MP20", 5, 2021),

        // ── HiSilicon Kirin ──────────────────────────────────────────────────
        SocEntry(listOf("KIRIN9000", "KIRIN 9000"), "Kirin 9000", SocBrand.KIRIN, "HiSilicon", "Mali-G78 MP24", 5, 2020),
        SocEntry(listOf("HI36A0", "KIRIN9000S"), "Kirin 9000s", SocBrand.KIRIN, "HiSilicon", "Maleoon 910", 7, 2023),
    )

    // Longest identifiers first so "SM8250-AC" wins over "SM8250".
    private val lookup: List<Pair<String, SocEntry>> =
        entries.flatMap { e -> e.keys.map { it.uppercase(Locale.US) to e } }
            .sortedByDescending { it.first.length }

    fun resolve(socModelRaw: String, hardware: String, board: String, glRenderer: String?): SocProfile {
        val candidates = buildList {
            if (socModelRaw.isNotBlank()) add(socModelRaw)
            if (hardware.isNotBlank()) add(hardware)
            if (board.isNotBlank()) add(board)
        }.map { it.trim().uppercase(Locale.US) }

        var entry: SocEntry? = null
        var matchedKey: String? = null
        outer@ for (candidate in candidates) {
            val direct = lookup.firstOrNull { (key, _) -> candidate == key || candidate.startsWith("$key-") || candidate.startsWith("$key ") }
            if (direct != null) {
                entry = direct.second
                matchedKey = direct.first
                break@outer
            }
            val base = candidate.substringBefore('-')
            val viaBase = lookup.firstOrNull { (key, _) -> key == base }
            if (viaBase != null) {
                entry = viaBase.second
                matchedKey = viaBase.first
                break@outer
            }
        }

        val rendererGpu = gpuFromRenderer(glRenderer)
        if (entry == null) {
            val vendor = vendorFor(candidates)
            val model = socModelRaw.ifBlank { hardware.ifBlank { board.ifBlank { "Unknown SoC" } } }.trim()
            return SocProfile(
                marketingName = model,
                dieBrand = if (vendor != null) vendor.uppercase(Locale.US) else "SILICON",
                dieModel = if (vendor != null) model else "UNKNOWN",
                vendor = vendor ?: "Unknown vendor",
                gpuName = rendererGpu,
                nodeNm = null,
                year = null,
                brand = brandFor(vendor),
                known = false,
                socModel = socModelRaw.ifBlank { "—" },
            )
        }

        val e = entry
        val (dieBrand, dieModel) = splitBrand(e.marketing, e.brand)
        return SocProfile(
            marketingName = e.marketing,
            dieBrand = dieBrand,
            dieModel = dieModel,
            vendor = e.vendor,
            gpuName = e.gpu ?: rendererGpu,
            nodeNm = e.nodeNm,
            year = e.year,
            brand = e.brand,
            known = true,
            socModel = matchedKey ?: socModelRaw,
        )
    }

    private fun splitBrand(marketing: String, brand: SocBrand): Pair<String, String> {
        val firstSpace = marketing.indexOf(' ')
        return if (firstSpace <= 0) {
            marketing.uppercase(Locale.US) to ""
        } else {
            marketing.substring(0, firstSpace).uppercase(Locale.US) to marketing.substring(firstSpace + 1)
        }
    }

    private fun vendorFor(candidates: List<String>): String? = when {
        candidates.any { it.startsWith("SM") || it.contains("QCOM") || it.contains("QUALCOMM") || it == "PINEAPPLE" || it == "KALAMA" || it == "TUNA" || it == "LAHAINA" } -> "Qualcomm"
        candidates.any { it.startsWith("MT") || it.contains("MTK") || it.contains("MEDIATEK") } -> "MediaTek"
        candidates.any { it.startsWith("S5E") || it.contains("EXYNOS") || it.contains("SAMSUNG") } -> "Samsung"
        candidates.any { it.startsWith("GS101") || it.startsWith("GS201") || it.contains("TENSOR") || it == "ZUMA" || it == "ZUMAPRO" } -> "Google"
        candidates.any { it.contains("KIRIN") || it.startsWith("HI3") || it.contains("HISILICON") } -> "HiSilicon"
        candidates.any { it.contains("UNISOC") || it.startsWith("T6") || it.startsWith("UMS") } -> "Unisoc"
        else -> null
    }

    private fun brandFor(vendor: String?): SocBrand = when (vendor) {
        "Qualcomm" -> SocBrand.SNAPDRAGON
        "MediaTek" -> SocBrand.DIMENSITY
        "Samsung" -> SocBrand.EXYNOS
        "Google" -> SocBrand.TENSOR
        "HiSilicon" -> SocBrand.KIRIN
        else -> SocBrand.GENERIC
    }

    fun gpuFromRenderer(renderer: String?): String? {
        val r = renderer?.trim().orEmpty()
        if (r.isEmpty()) return null
        Regex("""Adreno\s*(?:\(TM\)\s*)?(\d+)""", RegexOption.IGNORE_CASE).find(r)?.let { return "Adreno ${it.groupValues[1]}" }
        Regex("""(Mali-[A-Za-z0-9]+(?:\s*MP\d+)?)""").find(r)?.let { return it.groupValues[1] }
        Regex("""(Immortalis-[A-Za-z0-9]+(?:\s*MC\d+)?)""").find(r)?.let { return it.groupValues[1] }
        Regex("""(Xclipse\s*\d+)""", RegexOption.IGNORE_CASE).find(r)?.let { return it.groupValues[1].replaceFirstChar { c -> c.uppercase() } }
        Regex("""(Maleoon\s*\d+)""", RegexOption.IGNORE_CASE).find(r)?.let { return it.groupValues[1].replaceFirstChar { c -> c.uppercase() } }
        return null
    }
}
