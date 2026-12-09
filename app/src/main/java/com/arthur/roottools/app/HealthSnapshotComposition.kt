package com.arthur.roottools.app

import android.os.SystemClock
import com.arthur.roottools.data.DeviceHealthCollector
import com.arthur.roottools.data.DeviceHealthSnapshotRepository

/** Kept separate so ongoing app-shell work and this provider retain independent source ownership. */
internal fun AppContainer.createHealthSnapshotRepository(): DeviceHealthSnapshotRepository {
    val collector = DeviceHealthCollector(shell)
    return DeviceHealthSnapshotRepository(
        collect = collector::collectDurability,
        wallClock = System::currentTimeMillis,
        monotonicClock = SystemClock::elapsedRealtime,
    )
}
