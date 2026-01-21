package uz.greenwhite.messagebroker.config;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.rocksdb.*;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.File;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;

public class RocksDBConfigTests {
    private final RocksDBConfig rocksDBConfig = new RocksDBConfig();

    private final String TEST_PATH = "./test-rocksdb-data";

    @Test
    void testRocksDB() throws RocksDBException {
        ReflectionTestUtils.setField(rocksDBConfig, "dbPath", TEST_PATH);
        String path = (String) ReflectionTestUtils.getField(rocksDBConfig, "dbPath");

        RocksDB rocksDB = rocksDBConfig.rocksDB();

        Options options = (Options) ReflectionTestUtils.getField(rocksDB, "options_");

        assertNotNull(options);
        assertTrue(options.createIfMissing());
        assertEquals(64 * 1024 * 1024L, options.writeBufferSize());
        assertEquals(3, options.maxWriteBufferNumber());
        assertTrue(options.allowMmapReads());
        assertFalse(options.allowMmapWrites());
        assertEquals(path + "/wal", options.walDir());
        assertEquals(24 * 60 * 60L, options.walTtlSeconds());
        assertEquals(512, options.walSizeLimitMB());
        assertEquals(5, options.keepLogFileNum());
        assertEquals(5, options.recycleLogFileNum());
        assertFalse(options.manualWalFlush());
        assertEquals(WALRecoveryMode.AbsoluteConsistency, options.walRecoveryMode());
        assertInstanceOf(Statistics.class, options.statistics());

        File file = new File(TEST_PATH);
        assertTrue(file.exists());
        assertTrue(file.isDirectory());
    }

    @Test
    void testRockDBException() {
        try (MockedStatic<RocksDB> rocksDBStatic = Mockito.mockStatic(RocksDB.class)) {
            rocksDBStatic.when(() -> RocksDB.open(any(Options.class), anyString())).thenThrow(RocksDBException.class);

            ReflectionTestUtils.setField(rocksDBConfig, "dbPath", TEST_PATH);

            assertThrows(RocksDBException.class, rocksDBConfig::rocksDB);
        }
    }
}
