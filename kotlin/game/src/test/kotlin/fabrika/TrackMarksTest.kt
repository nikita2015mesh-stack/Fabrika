package fabrika

import org.junit.Assert.*
import org.junit.Test

class TrackMarksTest {
    private val drivers = Array(2) { CityDriver(Plan.sample(0),it) }
    private val marks = TrackMarks(drivers)

    @Test fun bothMachinesLeaveTwoStripsAndNewBattleStartsClean() {
        marks.update()
        assertEquals(0,marks.revision)
        drivers[0].p = CityPoint(16f,26.5f)
        drivers[1].p = CityPoint(40f,26.5f) // reverse
        marks.update()
        for (x in listOf(15f,39f)) {
            assertTrue(marks.shade(x,25.1f)>0)
            assertTrue(marks.shade(x,27.9f)>0)
            assertEquals(0f,marks.shade(x,26.5f),0f)
        }
        val revision = marks.revision
        marks.update()
        assertEquals(revision,marks.revision)
        assertEquals(0f,TrackMarks(drivers).shade(15f,25.1f),0f)
    }

    @Test fun pivotAccumulatesSmallStepsAndCorrectionLeavesNoBridge() {
        repeat(30) {
            drivers[0].hull += .02f
            marks.update()
        }
        assertTrue(marks.revision>0)
        val revision = marks.revision
        drivers[0].p = CityPoint(30f,26.5f)
        marks.update()
        assertEquals(revision,marks.revision)
    }
}
