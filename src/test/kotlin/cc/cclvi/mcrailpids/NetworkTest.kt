package cc.cclvi.mcrailpids

import kotlin.test.*

val sample = Network::class.java.getResource("/line-7.json")!!.readText()
val redstone = Key("redstone_hi_tech_park", "3", Role.D)
val farm = Key("zombified_piglin_farm", "4", Role.A)
val fortress = Key("fortress_portal", "1", Role.A)

class NetworkTest {
    @Test fun lineColours() {
        fun colour(json: String) = compileNetwork(json).calls.getValue(redstone).route.line.colour
        assertEquals(0x5EB6E4, colour(sample))
        val american = sample.replace("colour", "color")
        assertEquals(colour(sample), colour(american))
        assertFails { colour(american.replace("#5EB6E4", "blue")) }
        for (key in listOf("colour", "color")) {
            val other = if (key == "colour") "color" else "colour"
            assertFails { colour(sample.replace("\"colour\":", "\"$key\": \"#123456\", \"$other\":")) }
        }
        assertEquals(0x536378, colour(sample.replace("\"colour\": \"#5EB6E4\",", "")))
        assertEquals(0x00abcd, colour(sample.replace("#5EB6E4", "#00abcd")))
        for (bad in listOf("123456", "#fff", "#00000000", "#12345g")) {
            assertFails { colour(sample.replace("#5EB6E4", bad)) }
        }
    }

    @Test fun lineSeven() {
        val n = compileNetwork(sample)
        assertEquals(36, n.calls.size)
        assertEquals(farm, n.calls.getValue(redstone).next!!.key(Role.A))
        assertEquals("Paper Factory", n.calls.getValue(redstone.copy(platform = "2")).next!!.name)
        assertNull(n.calls.getValue(fortress).next)
        assertEquals("Mansion", n.calls.getValue(fortress.copy(platform = "4", role = Role.D)).next!!.name)
        assertTrue(n.transfers(n.calls.getValue(farm)).isEmpty())
    }

    @Test fun sharedTerminalAndTransfers() {
        val extra = """"3":{"name":"Other","short":"3","stops":[
            ["iron_town","03","A"],["fortress_portal","5","6"],["mansion","A","A"]]},"""
        val n = compileNetwork(sample.replace("\"7\": {", extra + "\"7\": {"))
        assertEquals("3", n.transfers(n.calls.getValue(fortress)).single().id)
        assertEquals("Mansion", n.calls.getValue(fortress.copy(platform = "5")).next!!.name)
        assertTrue(n.calls.containsKey(Key("iron_town", "03", Role.D)))
        for (role in Role.entries) assertTrue(n.calls.containsKey(Key("mansion", "A", role)))
        val message = assertFails { compileNetwork(sample.replace("\"7\": {",
            extra.replace("03", "1") + "\"7\": {")) }.message!!
        assertContains(message, "3 → Mansion")
        assertContains(message, "7 → Fortress Portal")
    }

    @Test fun invalidNetworks() {
        for (bad in listOf(
            sample.replace("\"version\": 1", "\"version\": 1, \"version\": 1"),
            sample.replace("\"Iron Town\"", "\"X\", \"iron_town\": \"Iron Town\""),
            sample.replace("\"Iron Town\"", "\" \""),
            sample.replace("[\"mansion\"", "[\"missing\""),
            sample.replace("[\"mansion\"", "[\"iron_town\""),
            sample.replace("\"3\", \"2\"", "3, \"2\""),
            sample.substringBefore("[\"iron_town\"") + """["iron_town","1","2"]]}}}"""
        )) assertFails { compileNetwork(bad) }
    }
}
