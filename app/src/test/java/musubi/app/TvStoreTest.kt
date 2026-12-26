package musubi.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TvStoreTest {
    private val pairing = mapOf("cert" to "abc", "host" to "10.0.0.2", "name" to "Sala TV", "alias" to "Sala")

    @Test fun `migrates the existing pairing, leaving the brand for the TV to report`() = assertEquals(
        listOf(SavedTv("1", alias = "Sala", name = "Sala TV", host = "10.0.0.2", cert = "abc")),
        migrateTvs(pairing, emptyMap<String, Any>()),
    )

    @Test fun `keeps the brand and the infrared mode that were in use`() {
        val tv = migrateTvs(pairing, mapOf("infrared" to true)).single()
        assertEquals(IrBrand.HISENSE, tv.brand)
        assertTrue(tv.infrared)
        assertEquals(IrBrand.LG, migrateTvs(pairing, mapOf("irBrand" to "LG")).single().brand)
    }

    @Test fun `migrates infrared without a pairing and nothing to nothing`() {
        val tv = migrateTvs(emptyMap<String, Any>(), mapOf("infrared" to true)).single()
        assertNull(tv.cert)
        assertEquals(IrBrand.HISENSE, tv.brand)
        assertEquals(emptyList<SavedTv>(), migrateTvs(emptyMap<String, Any>(), mapOf("infrared" to false)))
    }

    @Test fun `round trip keeps every field, and bad text decodes to nothing`() {
        val tvs = listOf(
            SavedTv("1", "Sala", "Sala TV", "10.0.0.2", "abc", IrBrand.HISENSE, "Hisense", true),
            SavedTv("3", cert = "finger", kind = TvKind.WEBOS, key = "sealed", uid = "u1", macs = listOf("02:00:00:00:00:01")),
            SavedTv("2", brand = IrBrand.LG, infrared = true),
        )
        assertEquals(tvs, decodeTvs(encodeTvs(tvs)))
        assertEquals(emptyList<SavedTv>(), decodeTvs("{"))
    }

    @Test fun `pairing adds a TV, renews the same one or completes the infrared entry it came from`() {
        val sala = SavedTv("1", "Sala", "Sala TV", "10.0.0.2", "old", IrBrand.HISENSE)
        val remote = SavedTv("2", brand = IrBrand.LG, infrared = true)
        val cuarto = SavedTv("3", name = "Cuarto", host = "10.0.0.3", cert = "new")
        assertEquals(listOf(sala, cuarto), afterPairing(listOf(sala), null, cuarto))
        assertEquals(
            listOf(sala.copy(cert = "new")),
            afterPairing(listOf(sala), null, SavedTv("3", name = "Sala TV", host = "10.0.0.2", cert = "new")),
        )
        val lg = SavedTv(
            "4", name = "LG", host = "10.0.0.4", cert = "finger", brand = IrBrand.LG, kind = TvKind.WEBOS,
            key = "sealed", uid = "u1",
        )
        assertEquals(listOf(sala, lg.copy(id = "2")), afterPairing(listOf(sala, remote), "2", lg))
        // A TV that kept its id but not its name or address is still the same one.
        assertEquals(
            listOf(lg.copy(name = "Otro", host = "10.0.0.9")),
            afterPairing(listOf(lg), null, lg.copy(id = "5", name = "Otro", host = "10.0.0.9")),
        )
    }

    @Test fun `the maker gives the brand, and known makers without codes get no infrared`() {
        assertEquals(IrBrand.HISENSE, brandOf("Hisense"))
        assertEquals(IrBrand.LG, brandOf("LGE"))
        assertNull(brandOf("MediaTek"))
        assertFalse(SavedTv("1", vendor = "Sony").mayUseInfrared)
        assertTrue(SavedTv("1", vendor = "MediaTek").mayUseInfrared)
        assertTrue(SavedTv("1").mayUseInfrared)
    }

    @Test fun `suggests the brand that is not saved yet`() {
        assertEquals(IrBrand.HISENSE, suggestedBrand(emptyList()))
        assertEquals(IrBrand.LG, suggestedBrand(listOf(SavedTv("1", brand = IrBrand.HISENSE))))
    }
}
