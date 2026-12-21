package global.sud.gi.white.demohost;

import android.os.Handler;
import android.os.Looper;
import global.sud.features.whitedemo.SUDWhiteDemoEntry;
import global.sud.gi.white.api.callback.SUDGIWhiteGameMonitorListener;
import global.sud.gi.white.api.model.SUDGIWhiteFrameMetricsPayload;
import global.sud.gi.white.api.model.SUDGIWhiteGameMonitorEvent;
import global.sud.gi.white.api.model.SUDGIWhiteGameMonitorEventType;
import global.sud.gi.white.api.model.SUDGIWhiteMemoryPayload;
import global.sud.gi.white.api.model.SUDGIWhiteStartupOutcome;
import global.sud.gi.white.api.model.SUDGIWhiteStartupPayload;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** 一次路由一个收集器。只输出局次、事件类型、阶段结果与统计值。 */
final class SUDGIWhiteDemoMonitor implements SUDGIWhiteGameMonitorListener {
    private static final long SAMPLE_INTERVAL_MS = 1_000;
    private static final int MAX_RETAINED_LAUNCHES = 8;
    private static final Handler main = new Handler(Looper.getMainLooper());
    private final String round;
    private final long generation;
    private final Map<String, Samples> launches = new LinkedHashMap<>();
    private int sequence;
    private volatile boolean detached;

    SUDGIWhiteDemoMonitor(int sequence, long generation) {
        round = "#" + sequence;
        this.generation = generation;
    }

    void detach() {
        detached = true;
    }

    void state(String name, int code) {
        if (!detached && generation == SUDWhiteDemoEntry.generation()) {
            SUDWhiteDemoEntry.record(round + " · " + name + (code == 0 ? "" : " · " + code));
        }
    }

    @Override
    public synchronized void onGameMonitorEvent(SUDGIWhiteGameMonitorEvent event) {
        if (detached) {
            return;
        }
        // 重启可能与上次的尾部事件交错，按真实启动分别统计，不把标识本身写入日志。
        Samples samples = launches.get(event.getLaunchId());
        if (samples == null) {
            if (launches.size() == MAX_RETAINED_LAUNCHES) {
                launches.remove(launches.keySet().iterator().next());
            }
            samples = new Samples(++sequence);
            launches.put(event.getLaunchId(), samples);
        }
        String summary = samples.summarize(event);
        if (summary == null) {
            return;
        }
        String line = round + "." + samples.number + " · " + summary;
        main.post(() -> {
            if (!detached && generation == SUDWhiteDemoEntry.generation()) {
                SUDWhiteDemoEntry.record(line);
            }
        });
    }

    private static final class Samples {
        final int number;
        private Long loadStarted;
        private boolean startupFinished;
        private final Average frameRates = new Average();
        private final Average memory = new Average();

        Samples(int number) {
            this.number = number;
        }

        String summarize(SUDGIWhiteGameMonitorEvent event) {
            long time = event.getEventTimeMonotonicMs();
            SUDGIWhiteGameMonitorEventType type = event.getType();
            if (event.getPayload() instanceof SUDGIWhiteStartupPayload) {
                if (startupFinished) {
                    return null;
                }
                SUDGIWhiteStartupOutcome outcome = ((SUDGIWhiteStartupPayload) event.getPayload()).getOutcome();
                String summary = type.name() + " · " + outcome.name();
                if (outcome != SUDGIWhiteStartupOutcome.REACHED) {
                    startupFinished = true;
                } else if (type == SUDGIWhiteGameMonitorEventType.PACKAGE_LOAD_START && loadStarted == null) {
                    loadStarted = time;
                } else if (type == SUDGIWhiteGameMonitorEventType.FIRST_FRAME_VISIBLE) {
                    startupFinished = true;
                    if (loadStarted != null && time >= loadStarted) {
                        summary += " · " + (time - loadStarted) + " ms";
                    }
                }
                return summary;
            }
            if (type == SUDGIWhiteGameMonitorEventType.FRAME_METRICS) {
                double fps = ((SUDGIWhiteFrameMetricsPayload) event.getPayload()).getCurrentFps();
                Double average = frameRates.add(time, fps);
                return average == null ? null : String.format(Locale.ROOT, "FPS · %.1f", average);
            }
            if (type == SUDGIWhiteGameMonitorEventType.MEMORY) {
                long bytes = ((SUDGIWhiteMemoryPayload) event.getPayload()).getProcessMemoryBytes();
                Double average = memory.add(time, bytes);
                return average == null ? null : "PSS · " + Math.round(average) + " B";
            }
            return type.name();
        }
    }

    private static final class Average {
        private Long windowStart;
        private long count;
        private double total;

        Double add(long time, double value) {
            if (windowStart == null) {
                windowStart = time;
            }
            total += value;
            count++;
            if (time - windowStart < SAMPLE_INTERVAL_MS) {
                return null;
            }
            double average = total / count;
            windowStart = time;
            count = 0;
            total = 0;
            return average;
        }
    }
}
