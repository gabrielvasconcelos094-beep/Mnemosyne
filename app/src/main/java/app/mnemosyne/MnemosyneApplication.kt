package app.mnemosyne

import android.app.Application

class MnemosyneApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
