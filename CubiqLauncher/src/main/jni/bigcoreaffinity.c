//
// Created by maks on 19.06.2023.
//

#define _GNU_SOURCE // we are GNU GPLv3

#include <linux/limits.h>
#include <unistd.h>
#include <stdio.h>
#include <fcntl.h>
#include <stdlib.h>
#include <sched.h>
#include <string.h>

#define FREQ_MAX 256
void bigcore_format_cpu_path(char* buffer, unsigned int cpu_core) {
    snprintf(buffer, PATH_MAX, "/sys/devices/system/cpu/cpu%i/cpufreq/cpuinfo_max_freq", cpu_core);
}

void bigcore_set_affinity() {
    char path_buffer[PATH_MAX];
    char freq_buffer[FREQ_MAX];
    char* discard;
    long nprocs = sysconf(_SC_NPROCESSORS_CONF);
    if (nprocs <= 0) {
        nprocs = 8;
    }
    if (nprocs > CPU_SETSIZE) {
        nprocs = CPU_SETSIZE;
    }

    unsigned long freqs[CPU_SETSIZE];
    memset(freqs, 0, sizeof(freqs));
    unsigned long max_freq = 0;
    unsigned int big_core_id = 0;
    unsigned int found_cores = 0;

    for (unsigned int cpu = 0; cpu < (unsigned int)nprocs; cpu++) {
        bigcore_format_cpu_path(path_buffer, cpu);
        int corefreqfd = open(path_buffer, O_RDONLY);
        if (corefreqfd != -1) {
            ssize_t read_count = read(corefreqfd, freq_buffer, FREQ_MAX - 1);
            close(corefreqfd);
            if (read_count > 0) {
                freq_buffer[read_count] = '\0';
                unsigned long core_freq = strtoul(freq_buffer, &discard, 10);
                freqs[cpu] = core_freq;
                found_cores++;
                if (core_freq >= max_freq) {
                    max_freq = core_freq;
                    big_core_id = cpu;
                }
            }
        }
    }

    if (found_cores == 0 || max_freq == 0) {
        printf("bigcore: unable to detect CPU frequencies, skipping affinity change\n");
        return;
    }

    // Spread workload across all high-frequency cores (>= 80% of max frequency)
    // instead of pinning onto a single prime core to reduce thermal hotspots.
    unsigned long threshold = (max_freq / 100UL) * 80UL;
    cpu_set_t bigcore_affinity_set;
    CPU_ZERO(&bigcore_affinity_set);
    unsigned int selected = 0;
    for (unsigned int cpu = 0; cpu < (unsigned int)nprocs; cpu++) {
        if (freqs[cpu] >= threshold) {
            CPU_SET_S(cpu, CPU_SETSIZE, &bigcore_affinity_set);
            selected++;
        }
    }
    if (selected == 0) {
        CPU_SET_S(big_core_id, CPU_SETSIZE, &bigcore_affinity_set);
        selected = 1;
    }

    printf("bigcore: selected %u high-freq CPU(s) (threshold %lu kHz, max %lu kHz, peak cpu%u)\n",
           selected, threshold, max_freq, big_core_id);
    int result = sched_setaffinity(0, CPU_SETSIZE, &bigcore_affinity_set);
    if (result != 0) {
        printf("bigcore: setting affinity failed: %s\n", strerror(result));
    } else {
        printf("bigcore: distributed current thread across performance cluster\n");
    }
}