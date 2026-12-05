package com.nisredvoznje.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Search finds stops however they are typed. */
class SearchKeyTest {
    private fun finds(typed: String, name: String) =
        assertTrue("\"$typed\" should find \"$name\"", typed.searchKey() in name.searchKey())

    @Test fun withoutAccents() {
        finds("cair", "Čair")
        finds("niska", "NIŠKA BANJA")
        finds("zeleznicka", "Železnička stanica")
    }

    @Test fun djForDj() {
        finds("djordje", "Đorđe")
        finds("Đorđe", "Djordje") // the same the other way round
    }

    @Test fun cyrillic() {
        finds("чаир", "Čair")
        finds("ћеле кула", "Ćele kula")
        finds("љубе", "Ljube Didića")
        finds("џ", "Džep")
    }

    @Test fun sameKeyBothScripts() = assertEquals("Trg kralja Milana".searchKey(), "Трг краља Милана".searchKey())
}
