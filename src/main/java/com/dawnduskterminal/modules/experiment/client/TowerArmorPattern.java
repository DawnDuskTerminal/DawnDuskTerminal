package com.dawnduskterminal.modules.experiment.client;

import com.dawnduskterminal.modules.terrain.block.TowerRune;

/** 各部位独立描绘。头盔、胸背各宽八格，袖甲和护腿各宽四格，护肩与靴面共用一组坐标。 */
final class TowerArmorPattern {
    private TowerArmorPattern() {}

    static void draw(TowerPixels art, TowerRune rune) {
        switch (rune) {
            case REAPPEARING_BLOCK -> {
                // 面甲保留正中的方孔，胸背以两道完整方框围住木芯。
                art.draw(8, 8, "..rRRr..", "rrR..Rrr", "..R..R..", "..rRRr..");
                art.draw(0, 9, "rrRRRRrr");
                art.draw(16, 9, "rrRRRRrr");
                art.draw(24, 8, ".rRRRRr.", "rR....Rr", ".R.RR.R.", ".R....R.", ".rRRRRr.");
                art.draw(
                        20,
                        22,
                        "rRrRrRrR",
                        "R......r",
                        "r.RRRR.R",
                        "R.R..R.r",
                        "r.R..R.R",
                        "R.RRRR.r",
                        "r......R",
                        "RrRrRrRr");
                art.draw(
                        32,
                        22,
                        "RrRrRrRr",
                        "r......R",
                        "R.RRRR.r",
                        "r.R..R.R",
                        "R.R..R.r",
                        "r.RRRR.R",
                        "R......r",
                        "rRrRrRrR");
                art.draw(16, 24, ".rr.", ".RR.", ".RR.", ".rr.");
                art.draw(28, 24, ".rr.", ".RR.", ".RR.", ".rr.");
                // 肩甲、护腕与护膝共用空心方环。
                art.draw(44, 20, "RRRR", "R..R", "R..R", "rrrr");
                art.draw(52, 20, "RRRR", "R..R", "R..R", "rrrr");
                art.draw(32, 13, ".RRR.", ".R.R.", ".rrr.");
                art.draw(37, 13, "rRr", "R.R", "rRr");
                art.draw(45, 13, "rRr", "R.R", "rRr");
                art.draw(40, 13, ".RRR.", ".R.R.", ".rrr.");
                art.draw(40, 35, "rrrrRRRRrrrrRRRR", "....R..R....R..R", "....R..R....R..R", "rrrrRRRRrrrrRRRR");
                art.draw(0, 28, "rrRRrrRRrrRRrrRR");
                art.draw(4, 30, "RRRR", "R..R", "R..R", "rrrr");
                art.draw(0, 30, "rrrr", "....", "....", "rrrr");
                art.draw(12, 30, "rrrr", "....", "....", "rrrr");
                art.draw(0, 22, "rrrrRRRRrrrrRRRR");
            }
            case TOWERDEV_BUILDER_TYPE2 -> {
                art.draw(8, 8, "R.r..r.R", ".r.RR.r.", "..R..R..", ".R....R.", "r......r");
                art.draw(24, 8, "..R..R..", ".R.rr.R.", "r.R..R.r", ".r....r.", "...RR...");
                art.draw(0, 8, "..R..R..", ".R..r.R.", "r..R...r", "..r.....", ".R......");
                art.draw(16, 8, "..R..R..", ".R.r..R.", "r...R..r", ".....r..", "......R.");
                art.draw(
                        20,
                        20,
                        "........",
                        "..r..r..",
                        ".RR..RR.",
                        ".r.RR.r.",
                        "..R..R..",
                        "r..RR..r",
                        "Rr....rR",
                        "..R..R..",
                        "..rRRr..",
                        "...rr...",
                        "...R....",
                        "........");
                art.draw(
                        32,
                        20,
                        "...rr...",
                        "..r..r..",
                        ".R.RR.R.",
                        "..R..R..",
                        "r..rr..r",
                        ".R....R.",
                        ".Rr..rR.",
                        "...RR...",
                        "r.R..R.r",
                        "r......r",
                        "Rr....rR",
                        "........");
                art.draw(16, 23, "R..R", ".rR.", "..r.", ".R..");
                art.draw(28, 23, "R..R", ".Rr.", ".r..", "..R.");
                art.draw(44, 20, "R..R", "rRRr", ".RR.", "R..R");
                art.draw(40, 20, "R..R", "rRRr", ".RR.", "R..R");
                art.draw(52, 20, "R..R", "rRRr", ".RR.", "R..R");
                art.draw(40, 32, ".R..", "R.r.", ".r.R", "..r.", "...R", "..R.", ".R..", "R...");
                art.draw(44, 32, "r...", ".R..", "..r.", "...R", "..r.", ".r.R", "R...", ".r..");
                art.draw(52, 32, "...r", "..R.", ".r..", "R...", ".r..", "R.r.", "...R", "..r.");
                art.draw(4, 27, "R..R", ".rr.", ".RR.", "....", "...R", "..r.", ".R..", "r..R", "rR..");
                art.draw(0, 28, "r...", ".R..", "..r.", "...R", "..r.", ".r.R", "R...", ".r..");
                art.draw(12, 27, "R..R", ".rr.", ".RR.", "....", "R...", ".r..", "..R.", "R..r", "..Rr");
                art.draw(32, 13, "R...R", ".rRr.", "..R..");
                art.draw(37, 13, "R.r", ".R.", "r.R");
                art.draw(45, 13, "r.R", ".R.", "R.r");
                art.draw(40, 13, "R...R", ".rRr.", "..R..");
                art.draw(4, 20, ".rR.", "R..R", ".rr.");
                art.draw(0, 20, ".Rr.", "R..R", ".rr.");
                art.draw(12, 20, ".Rr.", "R..R", ".rr.");
            }
            case ANTIBUILDER -> {
                // 反建的两块实心方片与两枚方环在胸前交错排列，外缘的双色边带绕过两肋。
                art.draw(8, 8, "rrr..ggg", "rGr..gRg", "rrr..ggg");
                art.draw(0, 9, "GG....rr");
                art.draw(16, 9, "gg....RR");
                art.draw(24, 8, ".GG..rrr", ".GG..rGr", ".....rrr", "ggg.....", "gRg..RR.", "ggg..RR.");
                art.draw(
                        20,
                        21,
                        "RGRGRGRG",
                        "........",
                        "rrr..GG.",
                        "rGr..GG.",
                        "rrr.....",
                        ".....ggg",
                        ".RR..gRg",
                        ".RR..ggg",
                        "........",
                        "GRGRGRGR");
                art.draw(
                        32,
                        21,
                        "GRGRGRGR",
                        "........",
                        ".GG..rrr",
                        ".GG..rGr",
                        ".....rrr",
                        "ggg.....",
                        "gRg..RR.",
                        "ggg..RR.",
                        "........",
                        "RGRGRGRG");
                art.draw(16, 21, "GRGR", "....", "....", "....", ".RR.", ".RR.", "....", "....", "....", "RGRG");
                art.draw(28, 21, "RGRG", "....", "....", "....", ".GG.", ".GG.", "....", "....", "....", "GRGR");
                art.draw(44, 20, "rrr.", "rGr.", "rrr.", "....");
                art.draw(52, 20, "ggg.", "gRg.", "ggg.", "....");
                art.draw(32, 13, ".GG..", ".GG..", ".....");
                art.draw(37, 13, "...", ".GG", ".GG");
                art.draw(45, 13, "...", "RR.", "RR.");
                art.draw(40, 13, "..RR.", "..RR.", ".....");
                art.draw(40, 33, "RRRR........rrrr", "RggR.GG......RR.", "RggR.GG......RR.", "rrrr........rrrr");
                art.draw(40, 38, "GGGGGGGGGGGGGGGG");
                art.draw(0, 29, "rrrr........rrrr");
                art.draw(4, 31, ".ggg", ".gRg", ".ggg");
                art.draw(0, 31, "....", ".RR.", ".RR.");
                art.draw(12, 30, ".rrr", ".rGr", ".rrr");
                art.draw(0, 35, "gggg.GG.....gggg");
                art.draw(0, 22, "GGRRGGRRGGRRGGRR");
            }
            case ANTIBUILDER_TYPE2 -> {
                // 二型的四枚方环均有异色内芯。上下两对方环的大小与颜色相反。
                art.draw(8, 8, "RRRRGGGG", "RggRGrrG", "RggRGrrG", "rrrrgggg");
                art.draw(0, 9, "RR..gggg", "GG..rrrr");
                art.draw(16, 9, "rrrr..GG", "gggg..RR");
                art.draw(24, 8, "ggggrrrr", "GrrGRggR", "GrrGRggR", "GGGGRRRR");
                art.draw(
                        20,
                        21,
                        "RGRGRGRG",
                        "........",
                        "rrrr.ggg",
                        "RGGR.gRg",
                        "rGGr.GGG",
                        "RRRR....",
                        "....gggg",
                        "rrr.GrrG",
                        "RgR.gRRg",
                        "RRR.GGGG",
                        "GRGRGRGR");
                art.draw(
                        32,
                        21,
                        "GRGRGRGR",
                        "........",
                        "ggg.rrrr",
                        "gRg.RGGR",
                        "GGG.rGGr",
                        "....RRRR",
                        "gggg....",
                        "GrrG.rrr",
                        "gRRg.RgR",
                        "GGGG.RRR",
                        "RGRGRGRG");
                art.draw(
                        16, 21, "GRGR", "....", "RRRR", "R..R", "RRRR", "....", "....", "GGGG", "G..G", "GGGG", "RGRG");
                art.draw(
                        28, 21, "RGRG", "....", "GGGG", "G..G", "GGGG", "....", "....", "RRRR", "R..R", "RRRR", "GRGR");
                art.draw(44, 20, "RRRR", "RGGR", "RGGR", "rrrr");
                art.draw(52, 20, "GGGG", "GRRG", "GRRG", "gggg");
                art.draw(32, 13, ".rrr.", ".rGr.", ".RRR.");
                art.draw(37, 13, "ggg", "gRg", "GGG");
                art.draw(45, 13, "rrr", "rGr", "RRR");
                art.draw(40, 13, ".ggg.", ".gRg.", ".GGG.");
                art.draw(40, 34, "RRRR", "RGGR", "RGGR", "rrrr");
                art.draw(44, 34, "....", ".GG.", ".GG.", "....");
                art.draw(52, 34, "....", ".RR.", ".RR.", "....");
                art.draw(40, 38, "rrrrggggRRRRgggg");
                art.draw(0, 28, "....rrrr....rrrr");
                art.draw(4, 30, "RRR.", "RGR.", "rrr.");
                art.draw(0, 30, "GGGG", "GRRG", "GRRG", "gggg");
                art.draw(12, 30, ".GGG", ".GRG", ".ggg");
                art.draw(0, 35, "GGRR........RRGG");
                art.draw(0, 22, "RGRGRGRGRGRGRGRG");
            }
            case E_115_REGENERATOR -> {
                art.draw(8, 8, ".R....R.", "..rPPr..", "..rWWr..", "r..rr..r", "P......P");
                art.draw(24, 8, "r......r", ".R....R.", "..rPPr..", "...WW...", "..r..r..");
                art.draw(0, 8, "..R.....", "...P..r.", "R...rR..", ".rP.....", "..W.....");
                art.draw(16, 8, ".....R..", ".r..P...", "..Rr...R", ".....Pr.", ".....W..");
                art.draw(
                        20,
                        20,
                        "........",
                        ".R....R.",
                        ".rP..Pr.",
                        "...rr...",
                        "..RPPr..",
                        ".rPWWPr.",
                        "..RPPr..",
                        ".r.rr.r.",
                        ".R....R.",
                        "...P....",
                        "........",
                        "........");
                art.draw(
                        32,
                        20,
                        "........",
                        "P......P",
                        ".R.rr.R.",
                        ".rR..Rr.",
                        "..r..r..",
                        "r..WW..r",
                        ".R.PP.R.",
                        "..R..R..",
                        "...rr...",
                        "...PP...",
                        "...W....",
                        "........");
                art.draw(16, 23, "...R", "..P.", "rR..", ".P..");
                art.draw(28, 23, "R...", ".P..", "..Rr", "..P.");
                art.draw(44, 20, "...R", "..P.", ".rP.", "r..R");
                art.draw(40, 20, "R...", ".P..", ".Pr.", "R..r");
                art.draw(52, 20, "R...", ".P..", ".Pr.", "R..r");
                art.draw(40, 32, "..R.", ".P..", ".r..", "R..r", "..P.", "...W", "..P.", ".r..");
                art.draw(44, 32, "R...", ".r..", "..P.", "...r", "..R.", ".P.r", "r...", "W...");
                art.draw(52, 32, "...R", "..r.", ".P..", "r...", ".R..", "r.P.", "...r", "...W");
                art.draw(4, 27, ".r..", "..P.", "...r", "..R.", ".r..", "P..r", ".rR.", "..W.", "..r.");
                art.draw(0, 28, "R...", ".r..", "..P.", "...r", "..R.", ".P.r", "r...", "W...");
                art.draw(12, 27, "..r.", ".P..", "r...", ".R..", "..r.", "r..P", ".Rr.", ".W..", ".r..");
                art.draw(32, 13, "R...R", ".rPr.", "..W..");
                art.draw(37, 13, "..R", ".P.", "r..");
                art.draw(45, 13, "R..", ".P.", "..r");
                art.draw(40, 13, "R...R", ".rPr.", "..W..");
                art.draw(4, 20, "r..r", ".PP.", "..W.");
                art.draw(0, 20, "r..r", ".PP.", ".W..");
                art.draw(12, 20, "r..r", ".PP.", ".W..");
            }
            case EXPERIMENT_065 -> {
                art.draw(8, 8, ".r.GG.r.", "..RggR..", "rRGGGRRr", ".R....R.");
                art.draw(24, 8, "..r..r..", "..RGGR..", ".GGrrGG.", "r..RR..r");
                art.draw(0, 8, "...gg...", "R..GG..R", "r.RrrR.r", ".r....r.");
                art.draw(16, 8, "...gg...", "R..GG..R", "r.RrrR.r", ".r....r.");
                art.draw(
                        20,
                        20,
                        "........",
                        ".r....r.",
                        ".R.gg.R.",
                        "..RGGR..",
                        "..rGGr..",
                        "rrrRRrrr",
                        ".G....G.",
                        "..gggg..",
                        "...rr...",
                        "...RR...",
                        "........",
                        "........");
                art.draw(
                        32,
                        20,
                        ".g....g.",
                        ".G.rr.G.",
                        "..GGGG..",
                        "...rr...",
                        "r..RR..r",
                        ".R....R.",
                        "..RrrR..",
                        "...gg...",
                        "..g..g..",
                        "..G..G..",
                        "...rr...",
                        "........");
                art.draw(16, 23, "r..r", ".GG.", ".rr.", "R..R");
                art.draw(28, 23, "r..r", ".GG.", ".rr.", "R..R");
                art.draw(44, 20, "r..r", "RGGR", ".gg.", ".rr.");
                art.draw(40, 20, "r..r", "RGGR", ".gg.", ".rr.");
                art.draw(52, 20, "r..r", "RGGR", ".gg.", ".rr.");
                art.draw(40, 32, "R..G", "r..g", ".RG.", "....", "gGGg", "....", ".rr.", ".RR.");
                art.draw(44, 32, "..r.", "..R.", ".rg.", "gGGg", "...r", "..r.", ".RR.", "....");
                art.draw(52, 32, ".r..", ".R..", ".gr.", "gGGg", "r...", ".r..", ".RR.", "....");
                art.draw(4, 27, "r.R.", "r.G.", ".GG.", "....", "..rR", ".r..", "R..g", ".GG.", ".rr.");
                art.draw(0, 28, "..r.", "..R.", ".rg.", "gGGg", "...r", "..r.", ".RR.", "....");
                art.draw(12, 27, ".R.r", ".G.r", ".GG.", "....", "Rr..", "..r.", "g..R", ".GG.", ".rr.");
                art.draw(32, 13, "r.G.r", ".GGG.", ".rrr.");
                art.draw(37, 13, "r.r", "GGR", ".r.");
                art.draw(45, 13, "r.r", "RGG", ".r.");
                art.draw(40, 13, "r.G.r", ".GGG.", ".rrr.");
                art.draw(4, 20, "r..r", "RGGR", ".gg.");
                art.draw(0, 20, "r..r", "RGGR", ".gg.");
                art.draw(12, 20, "r..r", "RGGR", ".gg.");
            }
            case EXPERIMENT_052 -> {
                // 052 的实心晶体沿用方雷的明暗分区，深色底框将其与重现符文的空心方框区分开来。
                art.draw(8, 8, "..kkkk..", "kkVRrrkk", "aaVRrraa", "kkRRRrkk");
                art.draw(0, 9, "kkkkkkkk", "rrRRRRrr", "aaaaaaaa");
                art.draw(16, 9, "kkkkkkkk", "rrRRRRrr", "aaaaaaaa");
                art.draw(24, 8, "..kkkk..", "kkrrRRkk", "aaRRRVaa", "kkrrRRkk", "..kkkk..");
                art.draw(
                        20,
                        21,
                        "RrRrRrRr",
                        "r......R",
                        "R......r",
                        "rkrrrrkR",
                        "RkVRRrkr",
                        "rkVRRrkR",
                        "RkRRRRkr",
                        "r......R",
                        "R......r",
                        "rRrRrRrR");
                art.draw(
                        32,
                        21,
                        "rRrRrRrR",
                        "R......r",
                        "r......R",
                        "R.rrrr.r",
                        "r.rRRV.R",
                        "R.rRRV.r",
                        "r.RRRR.R",
                        "R......r",
                        "r......R",
                        "RrRrRrRr");
                art.draw(16, 23, "aaaa", "....", ".Rr.", ".RR.", "....", "aaaa");
                art.draw(28, 23, "aaaa", "....", ".rR.", ".RR.", "....", "aaaa");
                art.draw(44, 20, "kkkk", "kVRk", "kRrk", "kkkk");
                art.draw(52, 20, "kkkk", "kRVk", "krRk", "kkkk");
                art.draw(32, 13, "kkkkk", "kVRrk", "kkkkk");
                art.draw(37, 13, "kkk", "rRR", "kkk");
                art.draw(45, 13, "kkk", "RRr", "kkk");
                art.draw(40, 13, "kkkkk", "krRVk", "kkkkk");
                art.draw(40, 34, "aaaaaaaaaaaaaaaa", "rrRRkRRkRRrrkRRk", "rrrrkRRkrrrrkRRk", "kkkkkkkkkkkkkkkk");
                art.draw(0, 28, "aaaaaaaaaaaaaaaa");
                art.draw(4, 30, "kkkk", "kVRk", "kRrk", "kkkk");
                art.draw(0, 30, "aaaa", "RRrr", "RRrr", "aaaa");
                art.draw(12, 30, "aaaa", "rrRR", "rrRR", "aaaa");
                art.draw(0, 35, "rrrr........rrrr");
                art.draw(0, 22, "aaaRRaRRaRRaRRaa");
            }
            case CARMINITE_BUILDER -> {
                art.draw(32, 13, ".r.R.", "R.R.R", ".r.r.");
                art.draw(37, 13, ".R.", "R.R", ".R.");
                art.draw(45, 13, ".R.", "R.R", ".R.");
                art.draw(40, 13, ".R.r.", "R.R.R", ".r.r.");
                art.draw(4, 20, "R.r.", ".r.R", "R.r.");
                art.draw(0, 20, ".r.R", "R.r.", ".r.R");
                art.draw(12, 20, ".r.R", "R.r.", ".r.R");
            }
            default -> throw new IllegalArgumentException("No armor design for " + rune);
        }
    }
}
