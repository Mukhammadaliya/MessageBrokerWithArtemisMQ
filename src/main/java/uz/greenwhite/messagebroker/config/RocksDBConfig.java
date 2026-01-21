package uz.greenwhite.messagebroker.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Profile;
import org.springframework.context.annotation.Configuration;
import org.rocksdb.*;

import java.nio.file.Path;
import java.nio.file.Paths;


@Configuration
@Profile("!test")
public class RocksDBConfig {
    @Value("${rocksdb.path:./rocksdb-data}")
    private String dbPath;

    static {
        RocksDB.loadLibrary();
    }

    @Bean
    public RocksDB rocksDB() throws RocksDBException {
        Options options = new Options()
                .setCreateIfMissing(true)
                .setWriteBufferSize(64 * 1024 * 1024) // 64MB write buffer
                .setMaxWriteBufferNumber(3)
                .setAllowMmapReads(true)
                .setAllowMmapWrites(false)

                // WAL (Write-Ahead Log) Settings
                .setWalDir(dbPath + "/wal")              // Separate directory for WAL files
                .setWalTtlSeconds(24 * 60 * 60)          // Keep WAL files for 24 hours
                .setWalSizeLimitMB(512)                  // Limit total WAL size to 512MB
                .setKeepLogFileNum(5)                    // Keep last 5 WAL files
                .setRecycleLogFileNum(5)                 // Reuse up to 5 log files
                .setManualWalFlush(false)                // Automatically flush WAL

                .setWalRecoveryMode(WALRecoveryMode.AbsoluteConsistency)

                .setInfoLogLevel(InfoLogLevel.WARN_LEVEL)
                .setMaxLogFileSize(10 * 1024 * 1024) // 10 mb
                .setLogFileTimeToRoll(86400) //1day

                .setStatistics(new Statistics());

        Path path = Paths.get(dbPath);
        path.toFile().mkdirs();

        return RocksDB.open(options, path.toString());
    }
}
