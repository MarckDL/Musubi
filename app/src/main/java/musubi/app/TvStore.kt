package musubi.app

import org.json.JSONArray
import org.json.JSONObject

enum class TvKind { ANDROID_TV, WEBOS }

/**
 * One physical TV. It is paired over Wi-Fi when it has a [cert]; [brand] is what infrared imitates and
 * [vendor] what the TV itself reports.
 */
data class SavedTv(
    val id: String,
    /** Name the user gave it; blank shows the one it announces. */
    val alias: String = "",
    val name: String? = null,
    val host: String? = null,
    val cert: String? = null,
    val brand: IrBrand? = null,
    val vendor: String? = null,
    /** The way it is being controlled now. */
    val infrared: Boolean = false,
    /** The system it speaks over Wi-Fi. */
    val kind: TvKind = TvKind.ANDROID_TV,
    /** webOS only: the key the TV gave this phone, sealed by [SecretBox]. */
    val key: String? = null,
    /** webOS only: the id it announces, to follow it when its address changes. */
    val uid: String? = null,
    /** webOS only: its network cards, to turn it on. */
    val macs: List<String> = emptyList(),
) {
    val label get() = alias.ifBlank { name ?: brand?.title ?: "Televisor" }

    /** False only for makers known to have no codes here; an unknown one is asked for its brand. */
    val mayUseInfrared get() = brand != null || vendor?.lowercase() !in withoutCodes
}

private val withoutCodes = setOf("sony", "tcl", "xiaomi", "philips", "sharp", "panasonic", "skyworth", "haier")

fun brandOf(vendor: String): IrBrand? {
    val maker = vendor.lowercase()
    return when {
        "hisense" in maker -> IrBrand.HISENSE
        maker == "lg" || maker == "lge" || maker.startsWith("lg ") -> IrBrand.LG
        else -> null
    }
}

/** The brand marked when adding by infrared: one that no saved TV has. */
fun suggestedBrand(tvs: List<SavedTv>) =
    IrBrand.entries.firstOrNull { brand -> tvs.none { it.brand == brand } } ?: IrBrand.HISENSE

/**
 * The list after a pairing succeeds with [new]. [target] is the entry that asked for Wi-Fi; without one a TV
 * of the same system and id, name or address is renewed, and otherwise it is added.
 */
fun afterPairing(tvs: List<SavedTv>, target: String?, new: SavedTv): List<SavedTv> {
    val old = tvs.find { it.id == target } ?: tvs.find {
        it.cert != null && it.kind == new.kind &&
            (new.uid != null && it.uid == new.uid || if (new.name != null) it.name == new.name else it.host == new.host)
    } ?: return tvs + new
    val paired = old.copy(
        name = new.name ?: old.name, host = new.host, cert = new.cert, infrared = false,
        brand = new.brand ?: old.brand, kind = new.kind, key = new.key, uid = new.uid,
    )
    return tvs.map { if (it.id == old.id) paired else it }
}

fun encodeTvs(tvs: List<SavedTv>): String = JSONArray(
    tvs.map {
        // put drops null values.
        JSONObject().put("id", it.id).put("alias", it.alias).put("name", it.name).put("host", it.host)
            .put("cert", it.cert).put("brand", it.brand?.name).put("vendor", it.vendor).put("infrared", it.infrared)
            .put("kind", it.kind.name).put("key", it.key).put("uid", it.uid)
            .put("macs", JSONArray(it.macs))
    },
).toString()

fun decodeTvs(text: String): List<SavedTv> = runCatching {
    val array = JSONArray(text)
    (0 until array.length()).map { index ->
        val tv = array.getJSONObject(index)
        fun text(key: String) = if (tv.has(key)) tv.getString(key) else null
        SavedTv(
            tv.getString("id"),
            tv.getString("alias"),
            text("name"),
            text("host"),
            text("cert"),
            IrBrand.entries.find { it.name == text("brand") },
            text("vendor"),
            tv.getBoolean("infrared"),
            TvKind.entries.find { it.name == text("kind") } ?: TvKind.ANDROID_TV,
            text("key"),
            text("uid"),
            tv.optJSONArray("macs")?.let { macs -> (0 until macs.length()).map(macs::getString) }.orEmpty(),
        )
    }
}.getOrDefault(emptyList())

/** What 0.7 and earlier kept: one pairing in the "tv" preferences and the infrared choice in "settings". */
fun migrateTvs(tv: Map<String, *>, settings: Map<String, *>): List<SavedTv> {
    val cert = tv["cert"] as? String
    val infrared = settings["infrared"] == true
    if (cert == null && !infrared) return emptyList()
    val chosen = IrBrand.entries.find { it.name == settings["irBrand"] }
    return listOf(
        SavedTv(
            "1",
            alias = tv["alias"] as? String ?: "",
            name = tv["name"] as? String,
            host = tv["host"] as? String,
            cert = cert,
            // Whoever used infrared was using the Hisense codes, the only ones until 0.7.
            brand = chosen ?: IrBrand.HISENSE.takeIf { infrared },
            infrared = infrared,
        ),
    )
}
