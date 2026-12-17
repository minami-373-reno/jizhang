package com.qingjizhang.app

import android.app.Application
import com.qingjizhang.app.data.LedgerRepo

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        LedgerRepo.get(this) // 预热仓库，保证监听服务首次回调时立即可用
    }
}
