package cl.duoc.pedidos360.kafkaadmin;

import java.util.*;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.common.config.ConfigResource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController @RequestMapping("/kafka")
public class KafkaAdminController {
    private final AdminClient admin;
    public KafkaAdminController(AdminClient admin) { this.admin=admin; }
    public record TopicRequest(String name,int partitions,short replicationFactor,Map<String,String> configs) {}
    public record PartitionRequest(int total) {}

    private void validateName(String name) {
        if (name==null || !name.matches("pedidos\\.[a-zA-Z0-9._-]{1,200}"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Usa un nombre bajo pedidos.");
    }
    private Map<String,String> validateConfigs(Map<String,String> configs) {
        if (configs==null) return Map.of();
        for (var entry:configs.entrySet()) {
            if (!Set.of("retention.ms","cleanup.policy","min.insync.replicas","segment.ms").contains(entry.getKey()) || entry.getValue()==null)
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Configuracion no permitida");
            try {
                if (entry.getKey().equals("cleanup.policy")) {
                    if (!Set.of("delete","compact","compact,delete","delete,compact").contains(entry.getValue())) throw new IllegalArgumentException();
                } else if (Long.parseLong(entry.getValue())<1) throw new IllegalArgumentException();
            } catch (IllegalArgumentException e) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Valor de configuracion invalido"); }
        }
        return configs;
    }
    @GetMapping("/topics") public Set<String> list() throws Exception {
        var names=new TreeSet<>(admin.listTopics().names().get(10,TimeUnit.SECONDS));
        names.removeIf(name->!name.startsWith("pedidos.")); return names;
    }
    @PostMapping("/topics") @ResponseStatus(HttpStatus.CREATED)
    public Map<String,String> create(@RequestBody TopicRequest request) throws Exception {
        validateName(request.name());
        if (request.partitions()<1 || request.partitions()>24 || request.replicationFactor()<1 || request.replicationFactor()>3)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Particiones 1-24, replicas 1-3");
        var topic=new NewTopic(request.name(),request.partitions(),request.replicationFactor()).configs(validateConfigs(request.configs()));
        admin.createTopics(List.of(topic)).all().get(10,TimeUnit.SECONDS);
        return Map.of("topic",request.name());
    }
    @GetMapping("/topics/{name}") public Map<String,Object> describe(@PathVariable String name) throws Exception {
        validateName(name);
        var description=admin.describeTopics(List.of(name)).allTopicNames().get(10,TimeUnit.SECONDS).get(name);
        var resource=new ConfigResource(ConfigResource.Type.TOPIC,name);
        var config=admin.describeConfigs(List.of(resource)).all().get(10,TimeUnit.SECONDS).get(resource);
        var partitions=description.partitions().stream().map(p->Map.of("partition",p.partition(),"leader",p.leader().id(),
            "replicas",p.replicas().stream().map(n->n.id()).toList(),"isr",p.isr().stream().map(n->n.id()).toList())).toList();
        var settings=new TreeMap<String,String>();
        for (String key:List.of("retention.ms","cleanup.policy","min.insync.replicas","segment.ms")) settings.put(key,config.get(key).value());
        return Map.of("topic",name,"partitions",partitions,"configs",settings);
    }
    @PutMapping("/topics/{name}/configs") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void configure(@PathVariable String name,@RequestBody Map<String,String> configs) throws Exception {
        validateName(name);
        var operations=validateConfigs(configs).entrySet().stream()
            .map(e->new AlterConfigOp(new ConfigEntry(e.getKey(),e.getValue()),AlterConfigOp.OpType.SET)).toList();
        admin.incrementalAlterConfigs(Map.of(new ConfigResource(ConfigResource.Type.TOPIC,name),operations)).all().get(10,TimeUnit.SECONDS);
    }
    @PutMapping("/topics/{name}/partitions") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void partitions(@PathVariable String name,@RequestBody PartitionRequest request) throws Exception {
        validateName(name);
        if (request.total()<1 || request.total()>24) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Total fuera de rango");
        // Kafka permite aumentar, no reducir particiones. No usar sobre flujos activos que requieren orden historico por clave.
        admin.createPartitions(Map.of(name,NewPartitions.increaseTo(request.total()))).all().get(10,TimeUnit.SECONDS);
    }
    @DeleteMapping("/topics/{name}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String name) throws Exception {
        validateName(name); admin.deleteTopics(List.of(name)).all().get(10,TimeUnit.SECONDS);
    }
    @GetMapping("/groups") public List<String> groups() throws Exception {
        return admin.listConsumerGroups().all().get(10,TimeUnit.SECONDS).stream().map(ConsumerGroupListing::groupId)
            .filter(g->g.startsWith("pedidos360-")).sorted().toList();
    }
    @GetMapping("/groups/{group}") public Map<String,Object> group(@PathVariable String group) throws Exception {
        if (!group.startsWith("pedidos360-")) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Grupo fuera del proyecto");
        var description=admin.describeConsumerGroups(List.of(group)).all().get(10,TimeUnit.SECONDS).get(group);
        var offsets=admin.listConsumerGroupOffsets(group).partitionsToOffsetAndMetadata().get(10,TimeUnit.SECONDS);
        Map<org.apache.kafka.common.TopicPartition,OffsetSpec> request=new HashMap<>();
        offsets.keySet().forEach(tp->request.put(tp,OffsetSpec.latest()));
        var ends=admin.listOffsets(request).all().get(10,TimeUnit.SECONDS);
        var positions=offsets.entrySet().stream().filter(e->e.getValue()!=null).map(e->Map.of(
            "topic",e.getKey().topic(),"partition",e.getKey().partition(),"committedOffset",e.getValue().offset(),
            "lag",Math.max(0,ends.get(e.getKey()).offset()-e.getValue().offset()))).toList();
        return Map.of("groupId",group,"state",description.state().toString(),"members",description.members().size(),"offsets",positions);
    }
    @ExceptionHandler(java.util.concurrent.ExecutionException.class)
    public ResponseEntity<Map<String,String>> execution(java.util.concurrent.ExecutionException error) {
        var cause=error.getCause();
        var status=cause instanceof org.apache.kafka.common.errors.TopicExistsException?HttpStatus.CONFLICT:
            cause instanceof org.apache.kafka.common.errors.InvalidPartitionsException || cause instanceof org.apache.kafka.common.errors.InvalidConfigurationException ? HttpStatus.BAD_REQUEST:HttpStatus.SERVICE_UNAVAILABLE;
        return ResponseEntity.status(status).body(Map.of("error",cause.getClass().getSimpleName(),"message",String.valueOf(cause.getMessage())));
    }
    @ExceptionHandler(java.util.concurrent.TimeoutException.class)
    public ResponseEntity<Map<String,String>> timeout() { return ResponseEntity.status(503).body(Map.of("error","Kafka no respondio dentro del plazo")); }
}
