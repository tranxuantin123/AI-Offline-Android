package com.example.aioffline

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A05.42 (Tín: "dùng tính năng vẽ bị bung thêm 100 tính năng … chat tự động sử dụng xưởng"). */
class DrawIntentTest {
    private fun draw(subject: String, forGame: Boolean = false) = DrawAsk.Draw(subject, forGame)
    private fun assertEquals(expected: DrawAsk.Draw, actual: DrawAsk?) =
        org.junit.Assert.assertEquals(expected, (actual as? DrawAsk.Draw)?.copy(rest = ""))
    private fun assertEquals(expected: DrawAsk, actual: DrawAsk?) = org.junit.Assert.assertEquals(expected, actual)
    private fun assertEquals(expected: String, actual: String) = org.junit.Assert.assertEquals(expected, actual)

    @Test fun drawingRequestsGoToTheStudio() {
        assertEquals(draw("con mèo"), DrawIntent.detect("vẽ con mèo"))
        assertEquals(draw("con mèo cam"), DrawIntent.detect("Vẽ giúp tôi một con mèo cam nhé"))
        assertEquals(draw("con mèo"), DrawIntent.detect("vẽ cho mình con mèo đi"))
        assertEquals(draw("con chó"), DrawIntent.detect("hãy vẽ con chó"))
        assertEquals(draw("con mèo"), DrawIntent.detect("vẽ con mèo được không?"))
        assertEquals(draw("con rắn"), DrawIntent.detect("vẽ lại con rắn đẹp hơn"))
        assertEquals(draw("hình tròn"), DrawIntent.detect("vẽ hình tròn"))
        assertEquals(draw("thức ăn cho rắn"), DrawIntent.detect("vẽ thức ăn cho rắn"))
        assertEquals(draw("con rồng"), DrawIntent.detect("tạo sprite con rồng"))
        assertEquals(draw("quả táo"), DrawIntent.detect("làm ảnh pixel quả táo"))
        // Typed without accents, and the accent typed as a separate mark (some keyboards).
        assertEquals(draw("con meo"), DrawIntent.detect("ve con meo"))
        assertEquals(draw("con mèo"), DrawIntent.detect("ve\u0303 con mèo"))
    }

    @Test fun pictureForAGame() {
        assertEquals(draw("nhân vật", true), DrawIntent.detect("dùng tính năng vẽ để vẽ nhân vật cho game"))
        assertEquals(draw("nhân vật", true), DrawIntent.detect("vẽ nhân vật cho game rắn săn mồi"))
        assertEquals(draw("nhân vật", true), DrawIntent.detect("vẽ thêm nhân vật vào game"))
        assertEquals(draw("máy bay", true), DrawIntent.detect("làm game bắn máy bay, vẽ máy bay đẹp"))
        assertEquals(DrawAsk.GameArt, DrawIntent.detect("làm đồ họa cho game"))
        assertEquals(DrawAsk.GameArt, DrawIntent.detect("làm đồ hoạ cho game"))
        assertEquals(DrawAsk.GameArt, DrawIntent.detect("game rắn săn mồi xấu quá"))
        assertEquals(DrawAsk.GameArt, DrawIntent.detect("vẽ lại game cho đẹp"))
        assertEquals(DrawAsk.GameArt, DrawIntent.detect("vẽ đồ họa cho game"))
        assertEquals(DrawAsk.GameArt, DrawIntent.detect("dùng ảnh trong xưởng"))
        assertEquals(DrawAsk.GameArt, DrawIntent.detect("thêm hình ảnh vào game"))
    }

    @Test fun theRestOfTheMessageIsKept() {
        assertEquals("làm game bắn máy bay,", (DrawIntent.detect("làm game bắn máy bay, vẽ máy bay đẹp") as DrawAsk.Draw).rest)
        assertEquals("rồi làm game rắn săn mồi", (DrawIntent.detect("vẽ con rắn rồi làm game rắn săn mồi") as DrawAsk.Draw).rest)
        // "táo" is "tạo" without accents: only the rest is read for "make a game", and here it is just "cho game…".
        val apple = DrawIntent.detect("vẽ quả táo cho game rắn săn mồi") as DrawAsk.Draw
        assertEquals("cho game rắn săn mồi", apple.rest)
        assertFalse(GameStudio.wantsNewGame(apple.rest))
        assertTrue(GameStudio.wantsNewGame((DrawIntent.detect("làm game bắn máy bay, vẽ máy bay đẹp") as DrawAsk.Draw).rest))
    }

    @Test fun nothingNamedOpensTheStudio() {
        assertEquals(DrawAsk.Open, DrawIntent.detect("dùng tính năng vẽ"))
        assertEquals(DrawAsk.Open, DrawIntent.detect("Dùng tính năng vẽ bị bung them 100 tính năng"))
        assertEquals(DrawAsk.Open, DrawIntent.detect("mở xưởng"))
        assertEquals(DrawAsk.Open, DrawIntent.detect("xưởng đồ họa"))
        assertEquals(DrawAsk.Open, DrawIntent.detect("vẽ đi"))
        assertEquals(DrawAsk.Open, DrawIntent.detect("AI có vẽ được không?"))
        assertEquals(DrawAsk.Open, DrawIntent.detect("vẽ gì đó đi"))
    }

    @Test fun otherMessagesAreLeftAlone() {
        assertNull(DrawIntent.detect("vẽ biểu đồ doanh thu"))
        assertNull(DrawIntent.detect("vẽ sơ đồ hệ thống"))
        assertNull(DrawIntent.detect("viết code python vẽ hình tròn"))
        assertNull(DrawIntent.detect("vẽ con mèo bằng canvas"))
        assertNull(DrawIntent.detect("cách vẽ con mèo"))
        assertNull(DrawIntent.detect("kể về con mèo"))
        // A05.46: a question about the picture just drawn (Tín, 09:55).
        assertNull(DrawIntent.detect("Nó vẽ cái gì vậy"))
        assertNull(DrawIntent.detect("bạn vẽ gì thế?"))
        assertNull(DrawIntent.detect("vẽ ra cái quái gì vậy trời"))
        assertNull(DrawIntent.detect("ke ve con meo"))
        assertNull(DrawIntent.detect("đi xuống dưới"))
        assertNull(DrawIntent.detect("làm game rắn săn mồi"))
        assertNull(DrawIntent.detect("làm game mới có đồ họa đẹp"))
        assertNull(DrawIntent.detect("sửa lỗi đăng nhập"))
        assertNull(DrawIntent.detect(""))
    }
}
