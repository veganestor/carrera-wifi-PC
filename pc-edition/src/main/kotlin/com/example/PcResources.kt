package com.example

/**
 * Desktop resource ID catalog mirroring Android's R.drawable / R.font constants
 * so the reused game models and controller resolve all visual and font assets
 * cleanly from classpath resources inside /pc-edition/src/main/resources/.
 */
object R {
    object drawable {
        const val char_caro = 1001
        const val char_giuly = 1002
        const val char_ludma = 1003
        const val char_nestor = 1004
        const val img_app_icon_fg = 1005
        const val img_chaser_canivare_1797857407419 = 1006
        const val img_chaser_nutriologa_1797857405506 = 1007
        const val img_edit_canivare_3d_1797862288123 = 1008
        const val img_edit_giuly_3d_1797862288805 = 1009
        const val img_edit_nutriologa_3d_1797862288040 = 1010
        const val img_front_canivare_3d_1797861606276 = 1011
        const val img_front_caro_3d_1797861574512 = 1012
        const val img_front_giuly_3d_1797861518795 = 1013
        const val img_front_ludma_3d_1797861570507 = 1014
        const val img_front_nestor_3d_1797861576803 = 1015
        const val img_front_nutriologa_3d_1797861604095 = 1016
        const val img_portrait_caro_3d = 1017
        const val img_portrait_giuly_3d = 1018
        const val img_portrait_ludma_3d = 1019
        const val img_portrait_nestor_3d = 1020
        const val img_rear2_nestor_3d_1797863070045 = 1021
        const val img_rear_canivare_3d_1797863078021 = 1022
        const val img_rear_caro_3d_1797863072790 = 1023
        const val img_rear_giuly_complete_3d = 1024
        const val img_rear_ludma_3d_1797863021323 = 1025
        const val img_rear_nutriologa_3d_1797863101260 = 1026
        const val img_suburbs_hero_1797782312283 = 1027
        const val img_suburbs_home_1797782309988 = 1028
        const val img_suburbs_skyline_backdrop_1797787907530 = 1029
        const val sprite_sheet_canivare_3d = 1030
        const val sprite_sheet_caro_3d = 1031
        const val sprite_sheet_giuly_3d = 1032
        const val sprite_sheet_ludma_3d = 1033
        const val sprite_sheet_nestor_3d = 1034
        const val sprite_sheet_nutriologa_3d = 1035
    }

    object font {
        const val fredoka = 2001
        const val nunito = 2002
    }
}

object PcAssetCatalog {
    val drawablePaths: Map<Int, String> = mapOf(
        R.drawable.char_caro to "drawable/char_caro.jpg",
        R.drawable.char_giuly to "drawable/char_giuly.jpg",
        R.drawable.char_ludma to "drawable/char_ludma.jpg",
        R.drawable.char_nestor to "drawable/char_nestor.jpg",
        R.drawable.img_app_icon_fg to "drawable/img_app_icon_fg.png",
        R.drawable.img_chaser_canivare_1797857407419 to "drawable/img_chaser_canivare_1797857407419.jpg",
        R.drawable.img_chaser_nutriologa_1797857405506 to "drawable/img_chaser_nutriologa_1797857405506.jpg",
        R.drawable.img_edit_canivare_3d_1797862288123 to "drawable/img_edit_canivare_3d_1797862288123.jpg",
        R.drawable.img_edit_giuly_3d_1797862288805 to "drawable/img_edit_giuly_3d_1797862288805.jpg",
        R.drawable.img_edit_nutriologa_3d_1797862288040 to "drawable/img_edit_nutriologa_3d_1797862288040.jpg",
        R.drawable.img_front_canivare_3d_1797861606276 to "drawable/img_front_canivare_3d_1797861606276.jpg",
        R.drawable.img_front_caro_3d_1797861574512 to "drawable/img_front_caro_3d_1797861574512.jpg",
        R.drawable.img_front_giuly_3d_1797861518795 to "drawable/img_front_giuly_3d_1797861518795.jpg",
        R.drawable.img_front_ludma_3d_1797861570507 to "drawable/img_front_ludma_3d_1797861570507.jpg",
        R.drawable.img_front_nestor_3d_1797861576803 to "drawable/img_front_nestor_3d_1797861576803.jpg",
        R.drawable.img_front_nutriologa_3d_1797861604095 to "drawable/img_front_nutriologa_3d_1797861604095.jpg",
        R.drawable.img_portrait_caro_3d to "drawable/img_portrait_caro_3d.png",
        R.drawable.img_portrait_giuly_3d to "drawable/img_portrait_giuly_3d.png",
        R.drawable.img_portrait_ludma_3d to "drawable/img_portrait_ludma_3d.png",
        R.drawable.img_portrait_nestor_3d to "drawable/img_portrait_nestor_3d.png",
        R.drawable.img_rear2_nestor_3d_1797863070045 to "drawable/img_rear2_nestor_3d_1797863070045.jpg",
        R.drawable.img_rear_canivare_3d_1797863078021 to "drawable/img_rear_canivare_3d_1797863078021.jpg",
        R.drawable.img_rear_caro_3d_1797863072790 to "drawable/img_rear_caro_3d_1797863072790.jpg",
        R.drawable.img_rear_giuly_complete_3d to "drawable/img_rear_giuly_complete_3d.jpg",
        R.drawable.img_rear_ludma_3d_1797863021323 to "drawable/img_rear_ludma_3d_1797863021323.jpg",
        R.drawable.img_rear_nutriologa_3d_1797863101260 to "drawable/img_rear_nutriologa_3d_1797863101260.jpg",
        R.drawable.img_suburbs_hero_1797782312283 to "drawable/img_suburbs_hero_1797782312283.jpg",
        R.drawable.img_suburbs_home_1797782309988 to "drawable/img_suburbs_home_1797782309988.jpg",
        R.drawable.img_suburbs_skyline_backdrop_1797787907530 to "drawable/img_suburbs_skyline_backdrop_1797787907530.jpg",
        R.drawable.sprite_sheet_canivare_3d to "drawable-nodpi/sprite_sheet_canivare_3d.png",
        R.drawable.sprite_sheet_caro_3d to "drawable-nodpi/sprite_sheet_caro_3d.png",
        R.drawable.sprite_sheet_giuly_3d to "drawable-nodpi/sprite_sheet_giuly_3d.png",
        R.drawable.sprite_sheet_ludma_3d to "drawable-nodpi/sprite_sheet_ludma_3d.png",
        R.drawable.sprite_sheet_nestor_3d to "drawable-nodpi/sprite_sheet_nestor_3d.png",
        R.drawable.sprite_sheet_nutriologa_3d to "drawable-nodpi/sprite_sheet_nutriologa_3d.png"
    )

    val fontPaths: Map<Int, String> = mapOf(
        R.font.fredoka to "font/fredoka.ttf",
        R.font.nunito to "font/nunito.ttf"
    )

    fun resolveDrawablePath(resId: Int): String? = drawablePaths[resId]

    fun resolveFontPath(fontId: Int): String? = fontPaths[fontId]
}
