package com.paulofersi.perdoc

import android.graphics.BitmapFactory
import android.widget.ImageView

object LogoAssetLoader {
    private const val LOGO_ASSET_PATH = "logo.png"

    fun loadInto(imageView: ImageView) {
        imageView.context.assets.open(LOGO_ASSET_PATH).use { input ->
            imageView.setImageBitmap(BitmapFactory.decodeStream(input))
        }
    }
}
