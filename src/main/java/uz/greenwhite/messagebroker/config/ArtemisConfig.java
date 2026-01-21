package uz.greenwhite.messagebroker.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.ser.std.ByteArraySerializer;
import jakarta.jms.ConnectionFactory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jms.annotation.EnableJms;
import org.springframework.jms.config.DefaultJmsListenerContainerFactory;
import org.springframework.jms.core.JmsTemplate;
import org.springframework.jms.support.converter.MappingJackson2MessageConverter;
import org.springframework.jms.support.converter.MessageConverter;
import org.springframework.jms.support.converter.MessageType;
import uz.greenwhite.messagebroker.artemis.enums.Queue;
import uz.greenwhite.messagebroker.artemis.managment.Addresses;
import uz.greenwhite.messagebroker.artemis.managment.QueueConfig;

@Configuration
@EnableJms
@Slf4j
@RequiredArgsConstructor
public class ArtemisConfig {
    private final ApplicationConfig config;
    private final Addresses addresses;

    @Bean
    public ObjectMapper objectMapper() {
        var mapper = new ObjectMapper();

        mapper.disable(SerializationFeature.FAIL_ON_EMPTY_BEANS);
        mapper.findAndRegisterModules();

        SimpleModule module = new SimpleModule();
        module.addSerializer(byte[].class, new ByteArraySerializer());
        mapper.registerModule(module);

        return mapper;
    }

    @Bean
    public MessageConverter jacksonJmsMessageConverter(ObjectMapper objectMapper) {
        MappingJackson2MessageConverter converter = new MappingJackson2MessageConverter();
        converter.setTargetType(MessageType.BYTES);
        converter.setTypeIdPropertyName(config.getTypeIdProperty());
        converter.setObjectMapper(objectMapper);
        return converter;
    }

    @Bean
    public JmsTemplate jmsTemplate(ConnectionFactory connectionFactory, MessageConverter messageConverter) {
        JmsTemplate template = new JmsTemplate(connectionFactory);
        template.setMessageConverter(messageConverter);
        template.setDeliveryPersistent(true);  // Messages survive broker restart
        template.setReceiveTimeout(config.getReceiveTimeout());
        return template;
    }

    @Bean
    public JmsTemplate delayedJmsTemplate(ConnectionFactory connectionFactory, MessageConverter messageConverter) {
        JmsTemplate template = new JmsTemplate(connectionFactory);
        template.setMessageConverter(messageConverter);
        template.setDeliveryPersistent(true);  // Messages survive broker restart
        template.setReceiveTimeout(config.getReceiveTimeout());
        return template;
    }

    @Bean
    public DefaultJmsListenerContainerFactory defaultJmsListenerContainerFactory(ConnectionFactory connectionFactory, MessageConverter messageConverter) {
        QueueConfig queueConfig = addresses.getQueueConfig(Queue.V1_DEFAULT);

        DefaultJmsListenerContainerFactory factory = new DefaultJmsListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(messageConverter);
        factory.setConcurrency(queueConfig.getConsumerConcurrency());  // min-max consumers
        factory.setSessionTransacted(true);
        return factory;
    }

    @Bean
    public DefaultJmsListenerContainerFactory mediaJmsListenerContainerFactory(ConnectionFactory connectionFactory, MessageConverter messageConverter) {
        QueueConfig queueConfig = addresses.getQueueConfig(Queue.V1_MEDIA);

        DefaultJmsListenerContainerFactory factory = new DefaultJmsListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(messageConverter);
        factory.setConcurrency(queueConfig.getConsumerConcurrency());  // min-max consumers
        factory.setSessionTransacted(true);
        return factory;
    }

    @Bean
    public DefaultJmsListenerContainerFactory orderJmsListenerContainerFactory(ConnectionFactory connectionFactory, MessageConverter messageConverter) {
        QueueConfig queueConfig = addresses.getQueueConfig(Queue.V1_INTEGRATION);

        DefaultJmsListenerContainerFactory factory = new DefaultJmsListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(messageConverter);
        factory.setConcurrency(queueConfig.getConsumerConcurrency());  // min-max consumers
        factory.setSessionTransacted(true);
        return factory;
    }

    @Bean
    public DefaultJmsListenerContainerFactory requestJmsListenerContainerFactory(ConnectionFactory connectionFactory, MessageConverter messageConverter) {
        QueueConfig queueConfig = addresses.getQueueConfig(Queue.REQUEST_SEND);

        DefaultJmsListenerContainerFactory factory = new DefaultJmsListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(messageConverter);
        factory.setConcurrency(queueConfig.getConsumerConcurrency());  // min-max consumers
        factory.setSessionTransacted(true);
        return factory;
    }

    @Bean
    public DefaultJmsListenerContainerFactory responseLoadJmsListenerContainerFactory(ConnectionFactory connectionFactory, MessageConverter messageConverter) {
        QueueConfig queueConfig = addresses.getQueueConfig(Queue.RESPONSE_LOAD);

        DefaultJmsListenerContainerFactory factory = new DefaultJmsListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(messageConverter);
        factory.setConcurrency(queueConfig.getConsumerConcurrency());  // min-max consumers
        factory.setSessionTransacted(true);
        return factory;
    }

    @Bean
    public DefaultJmsListenerContainerFactory responseSaveJmsListenerContainerFactory(ConnectionFactory connectionFactory, MessageConverter messageConverter) {
        QueueConfig queueConfig = addresses.getQueueConfig(Queue.RESPONSE_SAVE);

        DefaultJmsListenerContainerFactory factory = new DefaultJmsListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(messageConverter);
        factory.setConcurrency(queueConfig.getConsumerConcurrency());  // min-max consumers
        factory.setSessionTransacted(true);
        return factory;
    }

    @Bean
    public DefaultJmsListenerContainerFactory uploadFileJmsListenerContainerFactory(ConnectionFactory connectionFactory, MessageConverter messageConverter) {
        QueueConfig queueConfig = addresses.getQueueConfig(Queue.V1_UPLOAD_FILE);

        DefaultJmsListenerContainerFactory factory = new DefaultJmsListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(messageConverter);
        factory.setConcurrency(queueConfig.getConsumerConcurrency());  // min-max consumers
        factory.setSessionTransacted(true);
        return factory;
    }
}
