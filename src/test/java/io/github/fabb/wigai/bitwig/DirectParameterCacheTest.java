package io.github.fabb.wigai.bitwig;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DirectParameterCacheTest {

    @Test
    void 正規化した値を解像度128の整数に換算する() {
        assertEquals(0.0, DirectParameterCache.scale(0.0));
        assertEquals(127.0, DirectParameterCache.scale(1.0));
        assertEquals(64.0, DirectParameterCache.scale(0.5));
    }

    @Test
    void 読み戻しが許容差の内なら書き込みを確認できたとみなす() {
        assertTrue(DirectParameterCache.within(0.5, 0.51));
        assertFalse(DirectParameterCache.within(0.5, 0.6));
        assertFalse(DirectParameterCache.within(0.5, null));
    }

    @Test
    void 値を16384で割った読み戻しだけを二重正規化とみなす() {
        assertTrue(DirectParameterCache.looksDoubleNormalized(0.5, 0.5 / 16384.0));
        assertFalse(DirectParameterCache.looksDoubleNormalized(0.5, 0.5));
        assertFalse(DirectParameterCache.looksDoubleNormalized(0.01, 0.0));
        assertFalse(DirectParameterCache.looksDoubleNormalized(0.5, null));
    }

    @Test
    void プリセット名はファイルの基本名と大文字小文字と拡張子を無視して比べる() {
        assertTrue(BitwigEditFacade.presetMatchesFile("My Lead", "/a/b/my lead.bwpreset"));
        assertTrue(BitwigEditFacade.presetMatchesFile("Pad", "Pad.SerumPreset"));
        assertFalse(BitwigEditFacade.presetMatchesFile("Init", "/a/b/My Lead.bwpreset"));
        assertFalse(BitwigEditFacade.presetMatchesFile(null, "x.bwpreset"));
    }

    @Test
    void 書き込みの確認は正規化値の一致か表示文字列の変化で判定する() {
        assertEquals("ok", BitwigEditFacade.directStatus(0.5,
            new DirectParameterCache.Entry("a", "A", 0.5, "50%"), "10%"));
        assertEquals("ok_display_only", BitwigEditFacade.directStatus(0.75,
            new DirectParameterCache.Entry("a", "A", 0.5, "0.7480"), "0.5000"));
        assertEquals("unconfirmed", BitwigEditFacade.directStatus(0.75,
            new DirectParameterCache.Entry("a", "A", 0.5, "0.5000"), "0.5000"));
    }
}
