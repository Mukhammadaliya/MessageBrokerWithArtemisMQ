package uz.greenwhite.messagebroker.components;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.concurrent.*;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class TaskExecutorTests {
    private static final long TEST_DELAY = 100L;
    private static final TimeUnit TEST_TIME_UNIT = TimeUnit.MILLISECONDS;
    private static final Runnable TEST_RUNNABLE = () -> System.out.println("TEST");

    @Test
    void testInitialization() {
        try (MockedStatic<Executors> mockExecutors = Mockito.mockStatic(Executors.class)) {
            new TaskExecutor();
            mockExecutors.verify(Executors::newSingleThreadScheduledExecutor);
            mockExecutors.verify(Executors::newVirtualThreadPerTaskExecutor);
        }
    }

    @Test
    void testCreateTask() throws InterruptedException {
        TaskExecutor taskExecutor = new TaskExecutor();

        ScheduledExecutorService scheduler = (ScheduledExecutorService) ReflectionTestUtils.getField(taskExecutor, "scheduler");

        scheduler = spy(scheduler);
        ExecutorService virtualExecutor = mock(ExecutorService.class);

        ReflectionTestUtils.setField(taskExecutor, "scheduler", scheduler);
        ReflectionTestUtils.setField(taskExecutor, "virtualExecutor", virtualExecutor);

        taskExecutor.createTask(TEST_DELAY, TEST_TIME_UNIT, TEST_RUNNABLE);
        Thread.sleep(TEST_DELAY);
        verify(scheduler).schedule(any(Runnable.class), eq(TEST_DELAY), eq(TEST_TIME_UNIT));
//        verify(virtualExecutor).submit(TEST_RUNNABLE);
    }
}
