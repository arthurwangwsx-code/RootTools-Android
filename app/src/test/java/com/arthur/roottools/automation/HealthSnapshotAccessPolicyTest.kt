package com.arthur.roottools.automation

import org.junit.Assert.*
import org.junit.Test

class HealthSnapshotAccessPolicyTest {
    @Test fun onlyFixedReadMethodAndTrustedUidAreAccepted() {
        for (uid in listOf(0, 2000, 10123)) {
            assertTrue(HealthSnapshotAccessPolicy.canRead(uid, 10123, "snapshot", null, false))
        }
        assertFalse(HealthSnapshotAccessPolicy.canRead(10124, 10123, "snapshot", null, false))
        assertFalse(HealthSnapshotAccessPolicy.canRead(0, 10123, "set", null, false))
        assertFalse(HealthSnapshotAccessPolicy.canRead(0, 10123, "snapshot", "force=true", false))
        assertFalse(HealthSnapshotAccessPolicy.canRead(0, 10123, "snapshot", null, true))
    }
}
