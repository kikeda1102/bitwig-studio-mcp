package io.github.fabb.wigai.bitwig;

import io.github.fabb.wigai.common.error.BitwigApiException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArrangerPrintPlanTest {

    private static ArrangerPrintPlan.Region region(int track, int slot, double start, double length) {
        return new ArrangerPrintPlan.Region(track, slot, start, length);
    }

    @Test
    void 同じトラックの重なる区間と隣り合う区間は1つにまとめる() throws Exception {
        ArrangerPrintPlan plan = ArrangerPrintPlan.of(List.of(
            region(0, 0, 8, 4), region(0, 0, 0, 4), region(0, 0, 4, 4)));
        assertEquals(1, plan.intervals().size());
        assertEquals(0.0, plan.startBeats());
        assertEquals(12.0, plan.endBeats());
        assertEquals(12.0, plan.intervals().get(0).lengthBeats());
    }

    @Test
    void 離れた区間は別々に開始と停止の予定を持つ() throws Exception {
        ArrangerPrintPlan plan = ArrangerPrintPlan.of(List.of(region(1, 2, 0, 4), region(1, 2, 8, 4)));
        assertEquals(2, plan.intervals().size());
        assertEquals(4, plan.events().size());
    }

    @Test
    void 同じ拍では停止を開始より先に並べる() throws Exception {
        ArrangerPrintPlan plan = ArrangerPrintPlan.of(List.of(region(0, 0, 0, 4), region(1, 0, 4, 4)));
        List<ArrangerPrintPlan.Event> atFour = plan.events().stream().filter(e -> e.beat() == 4.0).toList();
        assertEquals(2, atFour.size());
        assertFalse(atFour.get(0).start());
        assertTrue(atFour.get(1).start());
    }

    @Test
    void 同じトラックで別のスロットを使う指定は断る() {
        assertThrows(BitwigApiException.class,
            () -> ArrangerPrintPlan.of(List.of(region(0, 0, 0, 4), region(0, 1, 8, 4))));
    }

    @Test
    void 長さが整数でない区間や範囲外の区間は断る() {
        assertThrows(BitwigApiException.class, () -> ArrangerPrintPlan.of(List.of(region(0, 0, 0, 1.5))));
        assertThrows(BitwigApiException.class, () -> ArrangerPrintPlan.of(List.of(region(0, 0, -1, 4))));
        assertThrows(BitwigApiException.class, () -> ArrangerPrintPlan.of(List.of(region(0, 0, 0, 513))));
        assertThrows(BitwigApiException.class, () -> ArrangerPrintPlan.of(List.of()));
    }

    @Test
    void 全体が1024拍を超える指定は断る() {
        assertThrows(BitwigApiException.class,
            () -> ArrangerPrintPlan.of(List.of(region(0, 0, 0, 4), region(0, 0, 1024, 4))));
    }

    @Test
    void オートメーションの値は点の間を直線でつなぐ() {
        List<BitwigEditFacade.AutomationPoint> points = List.of(
            new BitwigEditFacade.AutomationPoint(0, 0.0), new BitwigEditFacade.AutomationPoint(4, 1.0),
            new BitwigEditFacade.AutomationPoint(8, 0.0));
        assertEquals(0.5, BitwigEditFacade.interpolate(points, 2));
        assertEquals(1.0, BitwigEditFacade.interpolate(points, 4));
        assertEquals(0.25, BitwigEditFacade.interpolate(points, 7));
        assertEquals(0.0, BitwigEditFacade.interpolate(points, 20));
    }
}
