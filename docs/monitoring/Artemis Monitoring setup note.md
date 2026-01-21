# Apache Artemis JMX Exporter Setup Guide

## Step 1: Download JMX Exporter
1. Download jmx_prometheus_javaagent JAR file and place it in your broker's lib directory:
   [download link](https://repo1.maven.org/maven2/io/prometheus/jmx/jmx_prometheus_javaagent/1.0.1/jmx_prometheus_javaagent-1.0.1.jar)

```
your\broker-path\lib\jmx_prometheus_javaagent-1.0.1.jar
```

## Step 2: Configure JMX Exporter Authentication
1. Create configuration file `artemis-jmx-exporter.yml` in your broker's etc directory:
```yaml
lowercaseOutputName: true
lowercaseOutputLabelNames: true
rules:
   - pattern: "org.apache.activemq.artemis<broker=\"([^\"]*)\", component=addresses, address=\"([^\"]*)\", subcomponent=queues, routing-type=\"([^\"]*)\", queue=\"([^\"]*)\"><>([a-zA-Z0-9]+)"
     name: artemis_queue_$5
     labels:
        broker: "$1"
        address: "$2"
        routing_type: "$3"
        queue: "$4"

   - pattern: "org.apache.activemq.artemis<broker=\"([^\"]*)\", component=addresses, address=\"([^\"]*)\"><>([a-zA-Z0-9]+)"
     name: artemis_address_$3
     labels:
        broker: "$1"
        address: "$2"

   - pattern: "org.apache.activemq.artemis<broker=\"([^\"]*)\", component=addresses, address=\"([^\"]*)\"><>([a-zA-Z0-9]+)"
     name: artemis_address_$3
     labels:
        broker: "$1"
        address: "$2"

   - pattern: "^org.apache.activemq.artemis<broker=\"([^\"]*)\"><>([^:]*):\\s(.*)"
     attrNameSnakeCase: true
     name: artemis_$2

   - pattern: "^org.apache.activemq.artemis<broker=\"([^\"]*)\",\\s*component=addresses,\\s*address=\"([^\"]*)\"><>([^:]*):\\s(.*)"
     attrNameSnakeCase: true
     name: artemis_$3
     labels:
        address: $2

   - pattern: "^org.apache.activemq.artemis<broker=\"([^\"]*)\",\\s*component=addresses,\\s*address=\"([^\"]*)\",\\s*subcomponent=(queue|topic)s,\\s*routing-type=\"([^\"]*)\",\\s*(queue|topic)=\"([^\"]*)\"><>([^: ]*):\\s(.*)"
     attrNameSnakeCase: true
     name: artemis_$7
     labels:
        address: $2
        "$5": $6
```

## Step 3: Configure Artemis Startup with Security Parameters
1. Modify /etc/artemis.profile.cmd file. Find the JAVA_ARGS setting and add these configurations at the end (before the closing parenthesis):
```
-Djava.rmi.server.hostname=localhost -javaagent:your\broker-path\lib\jmx_prometheus_javaagent-1.0.1.jar=9404:your\broker-path\etc\artemis-jmx-exporter.yml
```
Note the important elements:
- RMI hostname is set to localhost
- Port number is set to 9404

## Step 4: Verify Setup
1. Restart your Artemis broker

2. Test endpoint:
```bash
curl https://localhost:9404/metrics
```

## Troubleshooting
1. General Issues:
   - Check Artemis logs for Java agent startup messages
   - Verify port 9404 is not in use

## Additional Resources
1. Grafana dashboard for Artemis [link](dashboards/Biruni%20message%20broker%20Dashboard.json)
