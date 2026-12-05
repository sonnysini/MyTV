package app.opentv

import app.opentv.data.repo.FotMobSignature
import org.junit.Assert.assertEquals
import org.junit.Test

class FotMobSignatureTest {

    // The value the server-side signer (relay, liveserieapi) computes for the same input.
    @Test
    fun signsLikeTheSite() {
        val got = FotMobSignature.sign(
            "https://www.fotmob.com/api/data/matches?date=20261205", 1796200000000L, FotMobSignature.SPARE,
        )
        assertEquals(
            "eyJib2R5Ijp7InVybCI6Ii9hcGkvZGF0YS9tYXRjaGVzP2RhdGU9MjAyNjEyMDUiLCJjb2RlIjoxNzk2MjAwMDAwMDAwLCJmb28iOiJwcm9kdWN0aW9uOjIwOWNjN2NmNjkxNGZmMTg2MWQ3NjFjNjg4YjRlNDEzNzMyODhjNTEiLCJidWlsZFRpbWUiOiIxNzk2MTM1MDUyMzMwIn0sInNpZ25hdHVyZSI6IkUwMENCNEQ5NEI3MkZCNEVBNTFGNDI5MzVCOUQzQUNCIn0=",
            got,
        )
    }

    @Test
    fun readsTheKeysFromTheBundle() {
        val js = """a={foo:"production:abc123",buildTime:"1796135052330"};x=`${'$'}{JSON.stringify(e)}0123456789abcdef0123`"""
        assertEquals(
            FotMobSignature.Keys("production:abc123", "1796135052330", "0123456789abcdef0123"),
            FotMobSignature.extract(js),
        )
    }
}
