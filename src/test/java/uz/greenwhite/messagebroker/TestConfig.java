package uz.greenwhite.messagebroker;

import org.mockito.Mockito;
import org.rocksdb.RocksDB;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.boot.test.context.TestConfiguration;

import uz.greenwhite.messagebroker.artemis.managment.ArtemisManager;
import uz.greenwhite.messagebroker.artemis.managment.ArtemisConnectionManager;

@TestConfiguration
public class TestConfig {
    @Primary
    @Bean
    public ArtemisManager artemisManager() {
        return Mockito.mock(ArtemisManager.class);
    }

    @Primary
    @Bean
    public ArtemisConnectionManager artemisConnectionManager() {
        return Mockito.mock(ArtemisConnectionManager.class);
    }

    @Primary
    @Bean
    public RocksDB rocksDB() {
        return Mockito.mock(RocksDB.class);
    }
}