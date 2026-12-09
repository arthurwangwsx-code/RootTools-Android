package com.arthur.roottools.data

/** Fixed, bounded reads only. No caller-controlled path or shell input. */
internal object DeviceDurabilityProbe {
    val command = """
        echo '__DURABILITY_SYSTEM__'
        printf 'boot_id='; head -c 80 /proc/sys/kernel/random/boot_id 2>/dev/null; echo
        echo '__DURABILITY_BATTERY__'
        for n in cycle_count charge_full charge_full_design capacity temp status voltage_now current_now; do
          printf '%s=' "${'$'}n"; head -c 128 "/sys/class/power_supply/battery/${'$'}n" 2>/dev/null; echo
        done
        echo '__DURABILITY_USB__'
        for n in voltage_now current_now; do
          printf '%s=' "${'$'}n"; head -c 128 "/sys/class/power_supply/usb/${'$'}n" 2>/dev/null; echo
        done
        echo '__DURABILITY_UFS__'
        count=0
        for d in /sys/bus/platform/devices/*.ufshc/health_descriptor /sys/bus/platform/devices/*ufs*/health_descriptor /sys/class/scsi_host/host*/device/health_descriptor; do
          count=${'$'}((count + 1)); [ "${'$'}count" -le 32 ] || break
          [ -d "${'$'}d" ] || continue
          printf 'eol='
          if [ -r "${'$'}d/eol_info" ]; then head -c 128 "${'$'}d/eol_info"; else head -c 128 "${'$'}d/pre_eol_info" 2>/dev/null; fi
          echo
          printf 'life_a='; head -c 128 "${'$'}d/life_time_estimation_a" 2>/dev/null; echo
          printf 'life_b='; head -c 128 "${'$'}d/life_time_estimation_b" 2>/dev/null; echo
          break
        done
        echo '__DURABILITY_THERMAL__'
        dumpsys thermalservice 2>/dev/null | grep -E 'Thermal Status:|Current temperatures from HAL:|Current cooling devices from HAL:|Temperature\{' | head -n 160
        true
    """.trimIndent()
}
