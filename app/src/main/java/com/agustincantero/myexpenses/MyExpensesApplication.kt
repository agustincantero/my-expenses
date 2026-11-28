package com.agustincantero.myexpenses

import android.app.Application

class MyExpensesApplication : Application() {
    val container by lazy { AppContainer(this) }
}
