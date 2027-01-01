package com.kyotaah.drizaki

import android.app.Application
import android.content.ComponentName
import android.content.pm.PackageManager
import com.kyotaah.drizaki.core.IslandBus
import com.kyotaah.drizaki.core.Lang
import com.kyotaah.drizaki.data.SettingsRepo
import com.kyotaah.drizaki.ui.SetTimerActivity
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class IslandApp : Application() {
    override fun onCreate() {
        super.onCreate()
        SettingsRepo.init(this)
        com.kyotaah.drizaki.data.ExtrasRepo.init(this)
        com.kyotaah.drizaki.service.StepRepo.start(this, IslandBus.scope)
        Lang.init(this)
        // «Таймер от помощника»: выключено — остров не предлагается в списке, когда просят поставить таймер
        IslandBus.scope.launch {
            SettingsRepo.state.map { it.timerFromAssistant }.distinctUntilChanged().collect { on ->
                runCatching {
                    packageManager.setComponentEnabledSetting(
                        ComponentName(this@IslandApp, SetTimerActivity::class.java),
                        if (on) PackageManager.COMPONENT_ENABLED_STATE_DEFAULT else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP,
                    )
                }
            }
        }
    }
}
