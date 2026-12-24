package com.apex.scaffold.interfaces.monitor.dashboard;

import com.apex.scaffold.interfaces.dto.monitor.MonitorSystemResponse;
import java.io.BufferedReader;
import java.io.FileReader;
import java.net.NetworkInterface;
import java.nio.file.FileStore;
import java.nio.file.FileSystems;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;

/**
 * 监控大盘主机资源采样器。
 *
 * <p>负责磁盘使用与网络收发采样：Linux 平台读取 {@code /proc/net/dev} 并基于两次采样差值
 * 计算收发速率，其他平台仅返回网卡状态。采样状态保存在实例内，需由调用方复用以计算速率。</p>
 *
 * @author Apex Team
 * @version 1.2.0
 * @since 1.2.0
 */
@Slf4j
final class MonitorHostMetrics {

    /** 网络速率计算允许的最小采样间隔（秒）。 */
    private static final double MIN_SAMPLE_INTERVAL_SECONDS = 0.5;

    /** 网络速率计算允许的最大采样间隔（秒）。 */
    private static final double MAX_SAMPLE_INTERVAL_SECONDS = 60;

    /** 网络速率上次采样（Linux /proc/net/dev）。 */
    private volatile Map<String, long[]> lastNetSample = Collections.emptyMap();

    /** 上次网络采样时间（纳秒）。 */
    private volatile long lastNetSampleNanos;

    /**
     * 采集磁盘使用。
     *
     * @return 磁盘使用列表
     */
    List<MonitorSystemResponse.DiskUsage> diskUsage() {
        List<MonitorSystemResponse.DiskUsage> list = new ArrayList<>();
        try {
            for (FileStore store : FileSystems.getDefault().getFileStores()) {
                long total = store.getTotalSpace();
                long usable = store.getUsableSpace();
                long free = store.getUnallocatedSpace();
                list.add(new MonitorSystemResponse.DiskUsage(
                        store.name(), store.type(), total, free, usable, safeRatio(total - usable, total)));
            }
        } catch (Exception e) {
            log.debug("采集磁盘指标失败: {}", e.getMessage());
        }
        return list;
    }

    /**
     * 采集网络使用（Linux 读取 /proc/net/dev 计算速率，其他平台仅网卡状态）。
     *
     * @return 网络使用列表
     */
    List<MonitorSystemResponse.NetworkUsage> networkUsage() {
        List<MonitorSystemResponse.NetworkUsage> list = new ArrayList<>();
        boolean linux = System.getProperty("os.name", "").toLowerCase().contains("linux");
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces != null && interfaces.hasMoreElements()) {
                NetworkInterface net = interfaces.nextElement();
                if (!net.isUp() || net.isLoopback() || net.isVirtual()) {
                    continue;
                }
                long rx = 0;
                long tx = 0;
                if (linux) {
                    long[] sample = linuxNetDev(net.getName());
                    if (sample != null) {
                        rx = sample[0];
                        tx = sample[1];
                    }
                }
                long speed = -1;
                list.add(new MonitorSystemResponse.NetworkUsage(net.getName(), net.isUp(), speed, rx, tx, 0, 0, false));
            }
            if (linux && !list.isEmpty()) {
                fillNetRates(list);
            }
        } catch (Exception e) {
            log.debug("采集网络指标失败: {}", e.getMessage());
        }
        return list;
    }

    /**
     * 读取 Linux /proc/net/dev 的累计收发字节。
     *
     * @param name 网卡名
     * @return [rxBytes, txBytes]
     */
    private long[] linuxNetDev(String name) {
        try (BufferedReader reader = new BufferedReader(new FileReader("/proc/net/dev"))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (!trimmed.startsWith(name + ":")) {
                    continue;
                }
                String[] parts = trimmed.substring(name.length() + 1).trim().split("\\s+");
                if (parts.length >= 9) {
                    return new long[] {Long.parseLong(parts[0]), Long.parseLong(parts[8])};
                }
            }
        } catch (Exception e) {
            log.debug("读取 /proc/net/dev 失败: {}", e.getMessage());
        }
        return null;
    }

    /**
     * 基于两次采样差值计算网络收发速率。
     *
     * @param usages 当前网络使用列表（原地更新速率字段）
     */
    private void fillNetRates(List<MonitorSystemResponse.NetworkUsage> usages) {
        Map<String, long[]> current = new LinkedHashMap<>();
        usages.forEach(u -> current.put(u.name(), new long[] {u.rxBytes(), u.txBytes()}));
        long now = System.nanoTime();
        if (!lastNetSample.isEmpty() && lastNetSampleNanos > 0) {
            double seconds = (now - lastNetSampleNanos) / 1_000_000_000.0;
            if (seconds > MIN_SAMPLE_INTERVAL_SECONDS && seconds < MAX_SAMPLE_INTERVAL_SECONDS) {
                List<MonitorSystemResponse.NetworkUsage> updated = new ArrayList<>();
                for (MonitorSystemResponse.NetworkUsage usage : usages) {
                    long[] prev = lastNetSample.get(usage.name());
                    if (prev != null) {
                        double rxRate = Math.max(0, (usage.rxBytes() - prev[0]) / seconds);
                        double txRate = Math.max(0, (usage.txBytes() - prev[1]) / seconds);
                        updated.add(new MonitorSystemResponse.NetworkUsage(
                                usage.name(),
                                usage.up(),
                                usage.speedMbps(),
                                usage.rxBytes(),
                                usage.txBytes(),
                                rxRate,
                                txRate,
                                true));
                    } else {
                        updated.add(usage);
                    }
                }
                lastNetSample = current;
                lastNetSampleNanos = now;
                usages.clear();
                usages.addAll(updated);
                return;
            }
        }
        lastNetSample = current;
        lastNetSampleNanos = now;
    }

    /**
     * 计算安全比例（除数为 0 或非法时返回 NaN）。
     *
     * @param numerator 分子
     * @param denominator 分母
     * @return 比例 0~1
     */
    private static double safeRatio(double numerator, double denominator) {
        if (Double.isNaN(numerator) || Double.isNaN(denominator) || denominator <= 0) {
            return Double.NaN;
        }
        return Math.min(1, Math.max(0, numerator / denominator));
    }
}
