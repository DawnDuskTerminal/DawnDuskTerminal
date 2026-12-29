package com.dawnduskterminal.modules.experiment.client;

import com.dawnduskterminal.modules.terrain.block.TowerRune;

/** 各部位独立描绘。头盔、胸背各宽八格，袖甲和护腿各宽四格，护肩与靴面共用一组坐标。 */
final class TowerArmorPattern {
    private TowerArmorPattern() {}

    static void draw(TowerPixels art, TowerRune rune) {
        switch (rune) {
            case REAPPEARING_BLOCK -> {
                art.draw(8, 8, ".rr..rr.", ".R....R.", "..RRRR..", "..R..R..", "r.r..r.r");
                art.draw(24, 8, "..rRRr..", "..R..R..", "..rRRr..", ".r....r.", ".R....R.");
                art.draw(0, 8, "rR....Rr", ".R....R.", "...rR...", "...r....", "........");
                art.draw(16, 8, "rR....Rr", ".R....R.", "...Rr...", "....r...", "........");
                art.draw(
                        20,
                        20,
                        "........",
                        "Rr....rR",
                        "........",
                        ".RR..RR.",
                        ".R....R.",
                        "...RR...",
                        "...Rr...",
                        ".r....r.",
                        ".rR..Rr.",
                        "........",
                        "...RR...",
                        "........");
                art.draw(
                        32,
                        20,
                        "...R....",
                        ".rR..Rr.",
                        ".R....R.",
                        "...rr...",
                        "..r..R..",
                        "..R..r..",
                        "...rr...",
                        ".R....R.",
                        ".rr..rr.",
                        "........",
                        "..R..R..",
                        "........");
                art.draw(16, 23, ".r..", ".R.r", "...R", "..Rr");
                art.draw(28, 23, "..r.", "r.R.", "R...", "rR..");
                art.draw(44, 20, ".rR.", "r..R", "r..r", ".Rr.");
                art.draw(40, 20, ".Rr.", "R..r", "r..r", ".rR.");
                art.draw(52, 20, ".Rr.", "R..r", "r..r", ".rR.");
                art.draw(40, 32, "rR.r", "R..R", "....", "..r.", "...R", ".r.R", "R..r", ".Rr.");
                art.draw(44, 32, "R..r", "...R", "r...", "RR.r", "....", ".r..", "Rr..", "....");
                art.draw(52, 32, "r..R", "R...", "...r", "r.RR", "....", "..r.", "..rR", "....");
                art.draw(4, 27, "RR..", "r..r", "....", ".rR.", ".R..", "....", "R..R", "r..r", "....");
                art.draw(0, 28, "R..r", "...R", "r...", "RR.r", "....", ".r..", "Rr..", "....");
                art.draw(12, 27, "..RR", "r..r", "....", ".Rr.", "..R.", "....", "R..R", "r..r", "....");
                art.draw(32, 13, "rR.Rr", "R...R", "rR.Rr");
                art.draw(37, 13, "rrR", "R..", "rR.");
                art.draw(45, 13, "Rrr", "..R", ".Rr");
                art.draw(40, 13, "rR.Rr", "R...R", "rR.Rr");
                art.draw(4, 20, "r..R", "R..r", ".rr.");
                art.draw(0, 20, "R..r", "r..R", ".rr.");
                art.draw(12, 20, "R..r", "r..R", ".rr.");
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
                art.draw(8, 8, "rR....Gg", "..R..G..", ".Gr..gR.", "g......r");
                art.draw(24, 8, ".GG..RR.", ".G....R.", "..g..r..", "r..gg..g");
                art.draw(0, 8, "gG....Rr", ".G....R.", "..g..r..", "..R.....", ".r......");
                art.draw(16, 8, "rR....Gg", ".R....G.", "..r..g..", ".....R..", "......r.");
                art.draw(
                        20,
                        20,
                        "........",
                        "rR....Gg",
                        ".R....G.",
                        ".rR..Gg.",
                        "..R..G..",
                        "..rkag..",
                        ".Gg..rR.",
                        ".G....R.",
                        "gG....Rr",
                        "........",
                        "........",
                        "........");
                art.draw(
                        32,
                        20,
                        "........",
                        "...Rr...",
                        "..r..R..",
                        "gg....Rr",
                        ".G....r.",
                        "..G..R..",
                        "...gg...",
                        "........",
                        "..r..g..",
                        ".Rr..gG.",
                        "........",
                        "........");
                art.draw(16, 23, "..Gg", "..G.", ".R..", "rR..");
                art.draw(28, 23, "gG..", ".G..", "..R.", "..Rr");
                art.draw(44, 20, "rR..", ".R..", "..G.", "..Gg");
                art.draw(40, 20, "..Rr", "..R.", ".G..", "gG..");
                art.draw(52, 20, "..Rr", "..R.", ".G..", "gG..");
                art.draw(40, 32, "Gg..", "g...", "..Rr", "..R.", "....", "..g.", ".G..", ".g..");
                art.draw(44, 32, ".RR.", ".R..", "..r.", "..g.", "...G", "...g", ".gG.", "....");
                art.draw(52, 32, ".RR.", "..R.", ".r..", ".g..", "G...", "g...", ".Gg.", "....");
                art.draw(4, 27, "Rr..", ".r..", "....", "...g", "..GG", "..g.", "r...", "R..g", "..gG");
                art.draw(0, 28, ".RR.", ".R..", "..r.", "..g.", "...G", "...g", ".gG.", "....");
                art.draw(12, 27, "..rR", "..r.", "....", "g...", "GG..", ".g..", "...r", "g..R", "Gg..");
                art.draw(32, 13, "rR.Gg", ".R.G.", "..k..");
                art.draw(37, 13, "r.G", "R.G", ".g.");
                art.draw(45, 13, "G.r", "G.R", ".g.");
                art.draw(40, 13, "gG.Rr", ".G.R.", "..k..");
                art.draw(4, 20, "Rr..", "..gG", "..g.");
                art.draw(0, 20, "..rR", "Gg..", ".g..");
                art.draw(12, 20, "..rR", "Gg..", ".g..");
            }
            case ANTIBUILDER_TYPE2 -> {
                art.draw(8, 8, ".r.gg.r.", "R.G..G.R", ".G.RR.G.", "r......r", "R......R");
                art.draw(24, 8, "g..rr..g", ".G.rr.G.", "..G..G..", "r..GG..r", ".R....R.");
                art.draw(0, 8, "..g..r..", ".G.RR.G.", "G.R..R.G", ".R....R.");
                art.draw(16, 8, "..r..g..", ".G.RR.G.", "G.R..R.G", ".R....R.");
                art.draw(
                        20,
                        20,
                        "...gg...",
                        "..g..g..",
                        ".G.RR.G.",
                        "r.G..G.r",
                        "R..gg..R",
                        ".R....R.",
                        "..R..R..",
                        "G..rr..G",
                        ".G....G.",
                        "..G..G..",
                        "...gg...",
                        "........");
                art.draw(
                        32,
                        20,
                        "...rr...",
                        "..R..R..",
                        ".R.gg.R.",
                        "r.G..G.r",
                        ".G....G.",
                        "g..RR..g",
                        "..R..R..",
                        ".G.rr.G.",
                        ".G....G.",
                        "..g..g..",
                        ".R....R.",
                        "........");
                art.draw(16, 23, "r..G", ".Rg.", ".GR.", "g..r");
                art.draw(28, 23, "G..r", ".gR.", ".RG.", "r..g");
                art.draw(44, 20, ".GG.", "R..R", "r..r", ".GR.");
                art.draw(40, 20, ".GG.", "R..R", "r..r", ".RG.");
                art.draw(52, 20, ".GG.", "R..R", "r..r", ".RG.");
                art.draw(40, 32, "r..G", ".Rg.", ".GR.", "g..r", "....", "g..R", ".GR.", ".RG.");
                art.draw(44, 32, "..G.", ".G..", "g..R", "..r.", ".R..", "R..G", "..G.", ".g..");
                art.draw(52, 32, ".G..", "..G.", "R..g", ".r..", "..R.", "G..R", ".G..", "..g.");
                art.draw(4, 27, ".G.R", "g.R.", ".r.g", "R.G.", ".g..", "G..R", "..R.", ".r.G", "..G.");
                art.draw(0, 28, "..G.", ".G..", "g..R", "..r.", ".R..", "R..G", "..G.", ".g..");
                art.draw(12, 27, "R.G.", ".R.g", "g.r.", ".G.R", "..g.", "R..G", ".R..", "G.r.", ".G..");
                art.draw(32, 13, "G.r.G", ".gRg.", "r.G.r");
                art.draw(37, 13, "G.R", ".r.", "R.G");
                art.draw(45, 13, "R.G", ".r.", "G.R");
                art.draw(40, 13, "G.r.G", ".gRg.", "r.G.r");
                art.draw(4, 20, "G..R", ".rg.", "R..G");
                art.draw(0, 20, "R..G", ".gr.", "G..R");
                art.draw(12, 20, "R..G", ".gr.", "G..R");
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
                art.draw(8, 8, ".Ya..aY.", "...rr...", "..rPRr..", "r..kk..r", "R......R");
                art.draw(24, 8, "...F....", ".r.aa.r.", "..rPRr..", "..krrk..", ".R....R.");
                art.draw(0, 8, ".R....Y.", "..r..a..", "R..R....", ".r...R..", ".....k..");
                art.draw(16, 8, ".Y....R.", "..a..r..", "....R..R", "..R...r.", "..k.....");
                art.draw(
                        20,
                        20,
                        "....Y...",
                        "...Fr...",
                        "...aa...",
                        "..kRRk..",
                        ".rRPRRr.",
                        ".rRRRrr.",
                        "..krrk..",
                        ".r....r.",
                        "R......R",
                        "...aa...",
                        "........",
                        "........");
                art.draw(
                        32,
                        20,
                        "........",
                        ".R....R.",
                        "r.r..r.r",
                        "..kkkk..",
                        "..rPrr..",
                        "..rRRk..",
                        "..kkkk..",
                        "r.r..r.r",
                        ".R....R.",
                        "...YY...",
                        "........",
                        "........");
                art.draw(16, 23, "aY..", "..r.", ".rR.", "R..r");
                art.draw(28, 23, "..Ya", ".r..", ".Rr.", "r..R");
                art.draw(44, 20, "aYaY", ".r..", ".Rr.", "..k.");
                art.draw(40, 20, "YaYa", "..r.", ".rR.", ".k..");
                art.draw(52, 20, "YaYa", "..r.", ".rR.", ".k..");
                art.draw(40, 32, "aYaY", "....", "r..r", ".RR.", ".rk.", "....", "Y..a", ".R..");
                art.draw(44, 32, ".R..", "..r.", "....", "Y...", "..r.", ".R..", "aYaY", "....");
                art.draw(52, 32, "..R.", ".r..", "....", "...Y", ".r..", "..R.", "YaYa", "....");
                art.draw(4, 27, "aYaY", "....", "...r", "..R.", "....", ".r..", "R..r", "rPRk", ".rr.");
                art.draw(0, 28, ".R..", "..r.", "....", "Y...", "..r.", ".R..", "aYaY", "....");
                art.draw(12, 27, "YaYa", "....", "r...", ".R..", "....", "..r.", "r..R", "kRPr", ".rr.");
                art.draw(32, 13, ".rkr.", ".RPR.", "..r..");
                art.draw(37, 13, ".ra", ".R.", "ra.");
                art.draw(45, 13, "ar.", ".R.", ".ar");
                art.draw(40, 13, ".rkr.", ".RPR.", "..r..");
                art.draw(4, 20, "aYaY", ".rr.", ".R..");
                art.draw(0, 20, "YaYa", ".rr.", "..R.");
                art.draw(12, 20, "YaYa", ".rr.", "..R.");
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
