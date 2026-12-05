plugins { id("com.android.asset-pack") version "9.1.1" }

assetPack {
    packName.set("game_assets")
    dynamicDelivery {
        deliveryType.set("install-time")
    }
}
