package fabrika

import org.junit.Assert.*
import org.junit.Test

class TurretSketchTest {
    private val box = TurretSketch(listOf(Vec(-18,-16),Vec(18,-16),Vec(18,16),Vec(-18,16)),true)

    @Test fun cornerToolsChangeOnlyOneCorner() {
        val bevel = box.corner(0,false)
        assertEquals(listOf(Vec(-18,-12),Vec(-14,-16)),bevel.path.take(2))
        val rounded = box.corner(0,true)
        assertEquals("",rounded.problem())
        assertEquals(box.path.drop(1),rounded.path.drop(7))
        assertEquals(Vec(-17,-15),rounded.path[3])
    }

    @Test fun cutKeepsLargerPieceAndHandlesVertexHits() {
        val slice = box.cut(Vec(10,-2),Vec(10,4))!!
        assertEquals(10f,slice.path.maxOf { it.x },.001f)
        val half = box.cut(box.path.first(),box.path[2])!!
        assertEquals(3,half.path.size)
        assertEquals("",half.problem())
        assertNull(box.cut(Vec(18,0),Vec(18,2)))
        assertNull(box.cut(Vec(0,0),Vec(0,0)))
    }

    @Test fun rejectsCrossingsAndDisconnectedCuts() {
        val v = box.path
        assertTrue(box.copy(path=listOf(v[0],v[2],v[1],v[3])).problem().isNotEmpty())
        val notch = box.copy(path=v.take(2)+listOf(Vec(18,16),Vec(4,16),Vec(4,0),Vec(-4,0),Vec(-4,16),v.last()))
        assertNull(notch.cut(Vec(-2,8),Vec(2,8)))
    }

    @Test fun appliesDimensionsWithoutChangingMount() {
        val part = Part(Kind.Башня,parent=3,x=12,z=23)
        box.cut(Vec(10,0),Vec(10,2))!!.copy(height=19,angle=90).applyTo(part)
        assertEquals(listOf(28,32,19,90,3,12,23),listOf(part.l,part.w,part.h,part.angle,part.parent,part.x,part.z))
        assertEquals(896f,Shape.area(part),.01f)
        assertEquals(14f,part.points.maxOf { it.x },.001f)
    }
}
