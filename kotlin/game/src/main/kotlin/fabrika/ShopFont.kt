package fabrika

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.PixmapTextureData

/** Five-bit scanlines. The atlas is sampled only at whole pixel multiples. */
internal class ShopFont {
    private val chars="АБВГДЕЖЗИЙКЛМНОПРСТУФХЦЧШЩЪЫЬЭЮЯ0123456789 /<>+-.:!?()#[]%=,*ABCDEFGHIJKLMNOPQRSTUVWXYZ"
    private val rows=listOf(
        "0e11111f111111","1f10101e11111e","1e11111e11111e","1f101010101010",
        "060a0a0a0a1f11","1f10101e10101f","1515150e151515","0e11010601110e",
        "11111315191111","0a041315191111","11121418141211","07090909090911",
        "111b1515111111","1111111f111111","0e11111111110e","1f111111111111",
        "1e11111e101010","0f10101010100f","1f040404040404","1111110f01010e",
        "040e1515150e04","11110a040a1111","12121212121f01","1111110f010101",
        "1515151515151f","15151515151f01","1808080e09090e","1111111d15151d",
        "1010101e11111e","1e01010f01011e","1215151d151512","0f11110f050911",
        "0e11131519110e","040c040404040e","0e11010204081f","1e01010e01011e",
        "02060a121f0202","1f101e0101110e","0608101e11110e","1f010204080808",
        "0e11110e11110e","0e11110f01020c","00000000000000","01010204081010",
        "02040810080402","08040201020408","0004041f040400","0000001f000000",
        "00000000000c0c","000c0c000c0c00","04040404040004","0e110102040004",
        "02040808080402","08040202020408","0a0a1f0a1f0a0a",
        "0e08080808080e","0e02020202020e","19190204081313","00001f001f0000",
        "00000000040408","0004150e150400",
        "0e11111f111111","1e11111e11111e","0f10101010100f","1e11111111111e",
        "1f10101e10101f","1f10101e101010","0f10101711110e","1111111f111111",
        "0e04040404040e","0702020202120c","11121418141211","1010101010101f",
        "111b1515111111","11191513111111","0e11111111110e","1e11111e101010",
        "0e11111115120d","1e11111e141211","0f10100e01011e","1f040404040404",
        "1111111111110e","11111111110a04","1111111515150a","11110a040a1111",
        "11110a04040404","1f01020408101f"
    )
    private val pixels=Pixmap(chars.length*6,7,Pixmap.Format.RGBA8888)
    private val texture:Texture
    init {
        check(chars.length==rows.size)
        rows.forEachIndexed { i,glyph ->
            for(j in 0..6) {
                val bits=glyph.substring(j*2,j*2+2).toInt(16)
                for(k in 0..4) if(bits and (16 shr k)!=0) pixels.drawPixel(i*6+k,j,-1)
            }
        }
        texture=Texture(PixmapTextureData(pixels,pixels.format,false,false,true))
        texture.setFilter(Texture.TextureFilter.Nearest,Texture.TextureFilter.Nearest)
    }
    fun draw(batch:SpriteBatch,str:String,cx:Int,y:Int,size:Int,color:Color):Boolean {
        val label=str.uppercase().replace('Ё','Е')
        if(label.any { it !in chars }) return false
        val unit=when {
            size>=17 -> 3
            size>=11 -> 2
            else -> 1
        }
        val step=if(unit==2 && size==11) 11 else unit*6
        var left=cx-(step*label.length-unit)/2
        batch.color=color
        for(ch in label) {
            if(ch!=' ') batch.draw(texture,left.toFloat(),720f-y-3*unit,5f*unit,7f*unit,
                chars.indexOf(ch)*6,0,5,7,false,false)
            left+=step
        }
        return true
    }
    fun dispose() { texture.dispose(); pixels.dispose() }
}
