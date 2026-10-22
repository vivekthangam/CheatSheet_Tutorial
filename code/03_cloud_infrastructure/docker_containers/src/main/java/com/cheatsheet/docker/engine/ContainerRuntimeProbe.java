package com.cheatsheet.docker.engine;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Optional;

/**
 * ============================================================================
 * CONTAINER RUNTIME PROBE & CGROUPS V2 DIAGNOSTIC ENGINE
 * Inspects Linux cgroups v2 subsystem limits, container CFS CPU quotas,
 * JVM memory ergonomic bounds, and PID isolation boundaries.
 * ============================================================================
 */
@SpringBootApplication
public class ContainerRuntimeProbe implements CommandLineRunner {

    public static void main(String[] args) {
        SpringApplication.run(ContainerRuntimeProbe.class, args);
    }

    public record ContainerMetrics(
            Instant timestamp,
            long processPid,
            int jvmAvailableProcessors,
            long jvmMaxMemoryBytes,
            long jvmTotalMemoryBytes,
            String cgroupsVersion,
            Optional<Long> cgroupsMemoryMaxBytes,
            Optional<Long> cgroupsMemoryCurrentBytes,
            Optional<String> cgroupsCpuMaxQuota,
            boolean isRunningAsPid1,
            boolean isRunningAsNonRoot
    ) {}

    @Component
    public static class RuntimeInspector {

        private static final Path CGROUP_V2_MEM_MAX = Path.of("/sys/fs/cgroup/memory.max");
        private static final Path CGROUP_V2_MEM_CUR = Path.of("/sys/fs/cgroup/memory.current");
        private static final Path CGROUP_V2_CPU_MAX = Path.of("/sys/fs/cgroup/cpu.max");
        private static final Path CGROUP_V1_MEM_LIMIT = Path.of("/sys/fs/cgroup/memory/memory.limit_in_bytes");

        public ContainerMetrics captureDiagnostics() {
            long pid = ProcessHandle.current().pid();
            int processors = Runtime.getRuntime().availableProcessors();
            long maxMem = Runtime.getRuntime().maxMemory();
            long totalMem = Runtime.getRuntime().totalMemory();

            String cgroupsVer = Files.exists(CGROUP_V2_MEM_MAX) ? "v2" :
                    Files.exists(CGROUP_V1_MEM_LIMIT) ? "v1" : "none/unrestricted";

            Optional<Long> memMax = readNumericCgroupFile(CGROUP_V2_MEM_MAX);
            Optional<Long> memCurrent = readNumericCgroupFile(CGROUP_V2_MEM_CUR);
            Optional<String> cpuMax = readStringCgroupFile(CGROUP_V2_CPU_MAX);

            boolean isPid1 = (pid == 1);
            boolean isNonRoot = !System.getProperty("user.name", "").equals("root");

            return new ContainerMetrics(
                    Instant.now(),
                    pid,
                    processors,
                    maxMem,
                    totalMem,
                    cgroupsVer,
                    memMax,
                    memCurrent,
                    cpuMax,
                    isPid1,
                    isNonRoot
            );
        }

        private Optional<Long> readNumericCgroupFile(Path path) {
            try {
                if (Files.exists(path)) {
                    String content = Files.readString(path).trim();
                    if (!"max".equalsIgnoreCase(content)) {
                        return Optional.of(Long.parseLong(content));
                    }
                }
            } catch (IOException | NumberFormatException ignored) {}
            return Optional.empty();
        }

        private Optional<String> readStringCgroupFile(Path path) {
            try {
                if (Files.exists(path)) {
                    return Optional.of(Files.readString(path).trim());
                }
            } catch (IOException ignored) {}
            return Optional.empty();
        }
    }

    private final RuntimeInspector inspector;

    public ContainerRuntimeProbe(RuntimeInspector inspector) {
        this.inspector = inspector;
    }

    @Override
    public void run(String... args) {
        ContainerMetrics metrics = inspector.captureDiagnostics();
        System.out.println("==================================================================");
        System.out.println("🐳 CONTAINER RUNTIME DIAGNOSTIC TELEMETRY REPORT");
        System.out.println("==================================================================");
        System.out.println(" • Process PID            : " + metrics.processPid() + (metrics.isRunningAsPid1() ? " (⚠️ WARNING: Running as PID 1 without init reaper!)" : " (Protected by subreaper)"));
        System.out.println(" • User Context           : " + (metrics.isRunningAsNonRoot() ? "✅ Non-Root Unprivileged (Secure)" : "🚨 ROOT USER (Security Risk!)"));
        System.out.println(" • Linux cgroups Mode     : " + metrics.cgroupsVersion());
        System.out.println(" • JVM Detected Cores     : " + metrics.jvmAvailableProcessors());
        System.out.println(" • JVM Max Heap Bound     : " + (metrics.jvmMaxMemoryBytes() / (1024 * 1024)) + " MB");
        metrics.cgroupsMemoryMaxBytes().ifPresent(max ->
                System.out.println(" • cgroups Memory Cap     : " + (max / (1024 * 1024)) + " MB"));
        metrics.cgroupsMemoryCurrentBytes().ifPresent(cur ->
                System.out.println(" • cgroups Current Usage  : " + (cur / (1024 * 1024)) + " MB"));
        metrics.cgroupsCpuMaxQuota().ifPresent(cpu ->
                System.out.println(" • cgroups CFS CPU Quota  : " + cpu + " (quota period)"));
        System.out.println("==================================================================");
    }
}
