package uz.greenwhite.messagebroker.components;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ScheduledExecutorService;

@Component("virtualTaskExecutor")
@RequiredArgsConstructor
public class TaskExecutor {
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    private final ExecutorService virtualExecutor = Executors.newVirtualThreadPerTaskExecutor();

    public void createTask(long delayTime, TimeUnit timeUnit, Runnable task) {
        scheduler.schedule(() -> {
            executeTask(task);
        }, delayTime, timeUnit);
    }

    public void executeTask(Runnable task) {
        virtualExecutor.submit(task);
    }
}
