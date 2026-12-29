package com.dawnduskterminal.modules.experiment.client;

import com.dawnduskterminal.modules.experiment.content.Experiment036;
import com.dawnduskterminal.modules.experiment.content.Experiment037;
import com.dawnduskterminal.modules.experiment.content.Experiment038;
import com.dawnduskterminal.modules.experiment.content.Experiment040;
import com.dawnduskterminal.modules.terrain.block.TowerRune;
import net.neoforged.neoforge.registries.DeferredItem;

/** 各工具按接合部单独构图，保留原刃和手柄。剑的护手沿 x+y=15 对称。 */
final class TowerToolArt {
    private TowerToolArt() {}

    static void draw(TowerPixels art, DeferredItem<?> item, TowerRune rune) {
        if (item == Experiment036.ITEM) {
            sword(art, rune);
        } else if (item == Experiment037.ITEM) {
            art.draw(9, 2, "-dtd-", "sTTws", "Twots", "tootd", ".ssd-");
            art.draw(8, 3, "t");
            art.draw(12, 7, "s");
            pick(art, rune);
        } else if (item == Experiment038.ITEM) {
            shiftBlade(art, 7, 1, 3, 3, 1);
            art.draw(9, 3, "sTwt--", "TTwoo-", "dtwots", ".sttsd", ".--dd-");
            hoe(art, rune);
        } else if (item == Experiment040.ITEM) {
            art.draw(7, 4, "--sws", "-TLwo", "sTwos", "stot-", ".sd--");
            shovel(art, rune);
        } else {
            shiftBlade(art, 5, 0, 6, 4, 1);
            shiftBlade(art, 5, 4, 4, 2, 1);
            art.draw(8, 4, "stTTs-", "dTwowt", "stoots", "..stsd", "..-dd-");
            axe(art, rune);
        }
    }

    /** 锄刃和斧刃向外平移，保留各自的边缘高光和镂空。 */
    private static void shiftBlade(TowerPixels art, int x, int y, int width, int height, int offset) {
        int step = art.unit();
        var image = art.image();
        for (int v = y * step; v < (y + height) * step; v++) {
            for (int u = x * step; u < (x + width) * step; u++) {
                image.setPixelRGBA(u - offset * step, v, image.getPixelRGBA(u, v));
            }
        }
        image.fillRect((x + width - offset) * step, y * step, offset * step, height * step, 0);
    }

    private static void sword(TowerPixels art, TowerRune rune) {
        switch (rune) {
            case GHAST_TRAP ->
                art.draw(2, 7, "--rR..-", "wtsRk..", "TtrwRk.", "drTRwRR", "-rPTrsr", "dkrrtt-", ".d-dTw-");
            case REAPPEARING_BLOCK ->
                art.draw(2, 7, "---..--", "tsTTTw-", "TTRRRT.", "dTRkRT.", "-tRRRT-", ".stTTs-", "..-dTt-");
            case ENCASED_FIRE_JET ->
                art.draw(2, 7, "---F..-", "wt.rY..", "ToFYrY.", "dRYWYrF", "-rFYF.-", ".drRot-", "..-dTw-");
            case ENCASED_SMOKER ->
                art.draw(2, 7, "--S...-", "wt-WS..", "ToWvrS.", "dTSWvW.", "-rTSW-S", "dtrTot-", ".d-dTw-");
            case CARMINITE_BUILDER ->
                art.draw(2, 7, "--R...-", "ttTtR-.", "TTRTRR.", "dtTrTt.", "-tRTRTR", "ddttTt-", ".d-dTt-");
            case ANTIBUILDER ->
                art.draw(2, 7, "-gG...-", "TGt.G-.", "TotdGG.", "dtTsd..", "-wRTttG", "sRwtoGg", ".s-dTT-");
            case EXPERIMENT_065 ->
                art.draw(2, 7, "-R....-", "wrt-GR.", "TwrRGG.", "dtYGR-.", "-tRYrt.", "sdttwrR", ".s-dTw-");
            default -> throw new IllegalArgumentException("No sword design for " + rune);
        }
    }

    private static void pick(TowerPixels art, TowerRune rune) {
        switch (rune) {
            case GHAST_TRAP ->
                art.draw(8, 1, ".R...R.", ".rP.Pr.", "TT.r.tw", "ww.R.wt", ".tTRot.", "..dtd..", ".......");
            case REAPPEARING_BLOCK -> art.draw(9, 2, "sLTTs", "TRRRo", "TRwRt", "wRRRs", "dtssd");
            case ENCASED_FIRE_JET ->
                art.draw(8, 1, "...R...", "..rFr..", ".ToYFt.", "woYWYrt", ".tFYRo.", "..trt..", "...d...");
            case ENCASED_SMOKER -> art.draw(9, 1, "...S..", "..WS..", "stWrt.", "TwSSts", "oWrros", ".dots.", "..d...");
            case CARMINITE_BUILDER ->
                art.draw(8, 1, "..R.R..", ".T.w.R.", "T.RTR.w", "wTowwTo", ".Rosor.", "..tRt..", "...r...");
            case ANTIBUILDER ->
                art.draw(8, 1, ".GGgg..", ".G..rR.", "TwddwR.", "wttsd.R", ".t.o.RR", "..t.Rr.", "...g...");
            case EXPERIMENT_069 -> art.draw(8, 2, ".rRRRr.", "T.G.G.t", "wo.Y.ow", ".tG.Gt.", "..rrr..");
            default -> throw new IllegalArgumentException("No pick design for " + rune);
        }
    }

    private static void hoe(TowerPixels art, TowerRune rune) {
        switch (rune) {
            case GHAST_TRAP -> art.draw(9, 3, "R...R.", "wR.r.w", "toRPtw", "..rto.", "..k..d");
            case REAPPEARING_BLOCK -> art.draw(9, 3, "sTTTT.", "TRRRo.", "wRsRt.", "oRRRs.", ".dtsd.");
            case ENCASED_FIRE_JET -> art.draw(9, 2, "..F...", ".TYF..", "woWYr.", ".dFYt.", "..dTos", "....td");
            case ENCASED_SMOKER -> art.draw(9, 1, "....W.", "..SS..", "...W..", "wtSrt.", "dTWot.", "..dsot", "....ts");
            case CARMINITE_BUILDER -> art.draw(9, 2, ".r.R...", "TR.T.R.", "wTRwTs.", ".t.R.R.", "..d.t.r", "......R");
            case ANTIBUILDER -> art.draw(9, 3, ".TTTgG.", "Ttd.G..", "rToG...", ".Rr.wwt", "..R...s");
            case EXPERIMENT_069 -> art.draw(9, 2, ".rRRr..", ".G..G..", "w.GG.T.", ".oGG.ts", ".G..G.t", "..rrr..");
            default -> throw new IllegalArgumentException("No hoe design for " + rune);
        }
    }

    private static void shovel(TowerPixels art, TowerRune rune) {
        switch (rune) {
            case GHAST_TRAP -> art.draw(6, 4, ".Rr....", ".wP.RR.", "..rPr..", "..wRtt.", ".t.rr..", "...k...");
            case REAPPEARING_BLOCK -> art.draw(7, 4, "dTTTs", "TRRRo", "TRsRT", "wRRRo", "dtssd");
            case ENCASED_FIRE_JET -> art.draw(6, 4, "...r...", "..FYR..", ".rYWYr.", ".wFYow.", ".tort..", "..d....");
            case ENCASED_SMOKER ->
                art.draw(6, 3, ".W.....", "..S....", ".TWvt..", "..SSow.", ".ToWr..", "..dtw..", "....s..");
            case CARMINITE_BUILDER -> art.draw(6, 4, "R.t.R..", ".TRT.R.", "r.two.r", ".R.TRw.", "..R.t.R");
            case ANTIBUILDER -> art.draw(6, 4, "..GGGg.", ".Got..r", "grTos.R", "..t.RR.", "...Rr..");
            case EXPERIMENT_069 -> art.draw(6, 4, "..RRr..", "..G.G..", ".w.Y.t.", "..G.G..", "..rrr..");
            default -> throw new IllegalArgumentException("No shovel design for " + rune);
        }
    }

    private static void axe(TowerPixels art, TowerRune rune) {
        switch (rune) {
            case GHAST_TRAP -> art.draw(8, 3, ".r...R.", "..R.r.t", "..PRw.o", ".wrTotr", "tt.d.Rr", "....rR.");
            case REAPPEARING_BLOCK -> art.draw(9, 4, "sTTTs.", "TRRRo.", "TRoRT.", "wRRRo.", ".dtss.");
            case ENCASED_FIRE_JET -> art.draw(8, 3, "...F...", "..rYr..", ".toWF..", "TwFYrT.", "..oRo..", "...t...");
            case ENCASED_SMOKER ->
                art.draw(8, 2, "....S..", "...WW..", "..SrrS.", ".TwSot.", "tWvTws.", "...sto.", ".....d.");
            case CARMINITE_BUILDER -> art.draw(8, 3, ".r..R..", ".T.R.w.", "..RtRt.", "TRtw.TT", "..RsR.t", "..d..rR");
            case ANTIBUILDER -> art.draw(8, 3, "...GGGg", "..Gg..g", ".Tt..R.", "wtTo.Rr", ".t.rR..", "..RR...");
            case EXPERIMENT_069 -> art.draw(8, 3, "..rRRr.", ".G...G.", "wtG.G.t", ".t.Y.ot", "..G.G.s", ".G.rrG.");
            default -> throw new IllegalArgumentException("No axe design for " + rune);
        }
    }
}
