package app.opentv.data.repo

import app.opentv.data.repo.FootballRepository.Phase
import app.opentv.data.repo.FootballRepository.Team
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The football data server's pages read into the home's matches. */
class DataServerParseTest {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val ids = mapOf("Inter" to 110L, "Monza" to 4007L)
    private fun team(name: String) = Team(ids[name] ?: FootballRepository.madeUpId(name), name)

    @Test
    fun `calendar games with scores, rounds and states`() {
        val body = """
            {"partite": [
              {"fs_mid": "8Mn7Y8Zh", "giornata": 1, "kickoff_ts": 1787416200, "casa": "Inter",
               "trasferta": "Monza", "stato": "finita", "gol_casa": 4, "gol_trasferta": 1},
              {"fs_mid": "pErcP8j2", "giornata": 16, "kickoff_ts": 1797615000, "casa": "Frosinone",
               "trasferta": "Inter", "stato": "programmata", "gol_casa": null, "gol_trasferta": null},
              {"fs_mid": "abcdEFGH", "kickoff_ts": 1797615000, "casa": "A", "trasferta": "B", "stato": "sconosciuto"},
              {"fs_mid": "noKickoff", "casa": "A", "trasferta": "B", "stato": "programmata"}
            ]}
        """
        val games = FootballRepository.parseGames(json, body, FootballRepository.SERIE_A, ::team)
        assertEquals(3, games.size)
        val (done, next, off) = games
        assertEquals(Phase.FINISHED, done.phase)
        assertEquals(4, done.homeScore)
        assertEquals(1, done.awayScore)
        assertEquals("1", done.round)
        assertEquals(1787416200_000L, done.kickoffUtcMillis)
        assertEquals(110L, done.home.id)
        assertEquals("https://a.espncdn.com/i/teamlogos/soccer/500/110.png", done.home.crestUrl)
        assertEquals(Phase.SCHEDULED, next.phase)
        assertNull(next.homeScore)
        assertTrue(next.home.id >= FootballRepository.NO_CREST)
        assertEquals("", next.home.crestUrl)
        assertEquals(Phase.OFF, off.phase)
        assertEquals(FootballRepository.SERIE_A, done.league)
    }

    @Test
    fun `a cup round without a number is its name`() {
        val body = """{"partite": [{"fs_mid": "EgODGq9F", "fase": "Ottavi", "turno": "Ottavi di finale",
            "kickoff_ts": 1788885900, "casa": "Inter", "trasferta": "Monza", "stato": "programmata"}]}"""
        val game = FootballRepository.parseGames(json, body, FootballRepository.CHAMPIONS, ::team).single()
        assertEquals("Ottavi di finale", game.round)
        assertEquals(FootballRepository.CHAMPIONS, game.league)
    }

    @Test
    fun `live minute with added time`() {
        val body = """{"date": "2026-12-18", "matches": [
            {"fs_mid": "8Mn7Y8Zh", "phase": "live", "minute": "90'", "added_time": 4, "score_home": 2, "score_away": 1},
            {"fs_mid": "pErcP8j2", "phase": "live", "minute": "HT", "added_time": null, "score_home": 0, "score_away": 0},
            {"fs_mid": "abcdEFGH", "phase": "cancelled", "minute": null}
        ]}"""
        val live = FootballRepository.parseLive(json, body)
        val stoppage = live.getValue(FootballRepository.matchId("8Mn7Y8Zh"))
        assertEquals(Phase.LIVE, stoppage.phase)
        assertEquals("90+4'", stoppage.minute)
        assertEquals(2, stoppage.homeScore)
        assertEquals("HT", live.getValue(FootballRepository.matchId("pErcP8j2")).minute)
        assertEquals(Phase.OFF, live.getValue(FootballRepository.matchId("abcdEFGH")).phase)
    }

    @Test
    fun `match ids are stable and apart`() {
        assertEquals(FootballRepository.matchId("8Mn7Y8Zh"), FootballRepository.matchId("8Mn7Y8Zh"))
        assertNotEquals(FootballRepository.matchId("8Mn7Y8Zh"), FootballRepository.matchId("8Mn7Y8Zi"))
        assertNotEquals(FootballRepository.matchId("abc"), FootballRepository.matchId("ABC"))
        assertTrue(FootballRepository.matchId("zzzzzzzzzz") > 0)
    }

    @Test
    fun `teams by name with their ESPN ids`() {
        val body = """{"squadre": [
            {"nome": "Inter", "espn_id": "110", "stemma": "https://a.espncdn.com/i/teamlogos/soccer/500/110.png"},
            {"nome": "Nessuno", "espn_id": null}
        ]}"""
        assertEquals(mapOf("Inter" to 110L), FootballRepository.parseTeams(json, body))
    }
}
