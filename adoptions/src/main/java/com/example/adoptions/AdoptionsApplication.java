package com.example.adoptions;

import org.jspecify.annotations.Nullable;
import org.springaicommunity.agent.tools.SkillsTool;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.BeanRegistrar;
import org.springframework.beans.factory.BeanRegistry;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.annotation.Id;
import org.springframework.data.jdbc.core.dialect.JdbcPostgresDialect;
import org.springframework.data.repository.ListCrudRepository;
import org.springframework.resilience.annotation.ConcurrencyLimit;
import org.springframework.resilience.annotation.EnableResilientMethods;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Controller;
import org.springframework.util.Assert;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.client.RestClient;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.registry.ImportHttpServices;

import javax.sql.DataSource;
import java.util.Collection;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

@SpringBootApplication
public class AdoptionsApplication {

    public static void main(String[] args) {
        SpringApplication.run(AdoptionsApplication.class, args);
    }

    @Bean
    JdbcPostgresDialect jdbcPostgresDialect() {
        return JdbcPostgresDialect.INSTANCE;
    }

}

@EnableResilientMethods
@Configuration
@ImportHttpServices(CatFactsClient.class)
class CatFactsConfiguration {
}

interface CatFactsClient {

    @GetExchange("https://www.catfacts.net/api")
    CatFacts facts();
}

/*
@Component
class CatFactsClient {

    private final RestClient http;

    CatFactsClient(RestClient.Builder http) {
        this.http = http.build();
    }

    CatFacts facts() {
        return this.http
                .get()
                .uri("https://www.catfacts.net/api")
                .retrieve()
                .body(CatFacts.class);
    }
}
*/

@Controller
@ResponseBody
class CatFactsController {

    private final CatFactsClient client;

    private final AtomicInteger counter = new AtomicInteger(0);

    CatFactsController(CatFactsClient client) {
        this.client = client;
    }

    @ConcurrencyLimit(10)
    @Retryable(maxRetries = 5, includes = IllegalStateException.class)
    @GetMapping("/cats")
    Collection<CatFact> facts() {
        if (this.counter.getAndIncrement() < 5) {
            IO.println("boom!");
            throw new IllegalStateException("Boom!");
        }

        IO.println("no boom!");
        return this.client.facts().facts();
    }
}

record CatFacts(Collection<CatFact> facts) {
}

record CatFact(String fact) {
}

// spring data jdbc
interface DogRepository extends ListCrudRepository<Dog, Integer> {

    Collection<Dog> findByOwner(String owner);

    // select * from dog where name = ?
    Collection<Dog> findByName(String name);
}

// look mom, no Lombok!
record Dog(@Id int id, String name, String owner, String description) {
}


class MyBeanRegistrar implements BeanRegistrar {

    @Override
    public void register(BeanRegistry registry, Environment env) {
        // implicit
//        registry.registerBean(MyRunner.class, myRunnerSpec -> myRunnerSpec.supplier(supplierContext -> new MyRunner(supplierContext.bean(DataSource.class))));

    }
}


@Controller
@ResponseBody
class VrtualThreadsController {

    private final RestClient http;

    VrtualThreadsController(RestClient.Builder http) {
        this.http = http.build();
    }

    @GetMapping("/delay")
    String delay() {
        var note = Thread.currentThread() + "::";
        var response = this.http
                .get()
                .uri("http://localhost:9000/delay/5")
                .retrieve()
                .body(String.class);
        note += Thread.currentThread();
        IO.println("note:" + note);
        return response;
    }
}

//
// Pooch Palace
//

@Controller
@ResponseBody
class AssistantController {

    private final ChatClient ai;

    AssistantController(ChatClient.Builder ai) {
        var sk = SkillsTool
                .builder()
                .addSkillsResource(new ClassPathResource("/META-INF/skills"))
                .build();
        this.ai = ai
                .defaultTools(sk)
                .build();
    }

    @GetMapping("/ask")
    @Nullable
    String ask(@RequestParam String question) {
        return this.ai
                .prompt()
                .user(question)
                .call()
                .content();
    }
}


@Configuration
@Import(MyBeanRegistrar.class)
class MyConfig {

//    @Bean
//    MyRunner runner() {
//        return new MyRunner("ULS");
//    }
}

// explicit: Java configuration
// implicit: @Component
//@Service
//@Repository
//@Controller

//@Component
class MyRunner implements ApplicationRunner {

    MyRunner(DataSource dataSource) {
        Assert.notNull(dataSource, "db shouldnt be null!");
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        IO.println("konichiwa!!");
    }
}

@Controller
@ResponseBody
class DogsController {

    private final DogRepository repository;

    DogsController(DogRepository repository) {
        this.repository = repository;
    }

    @GetMapping(value = "/dogs", version = "2.0")
    Collection<Dog> dogsv2() {
        return repository.findAll();
    }

    @GetMapping(value = "/dogs", version = "1.0")
    Collection<Map<String, Object>> dogsv1() {
        return repository.findAll()
                .stream()
                .map(d -> Map.of("id", (Object) d.id(), "fullName", d.name()))
                .toList();
    }
}