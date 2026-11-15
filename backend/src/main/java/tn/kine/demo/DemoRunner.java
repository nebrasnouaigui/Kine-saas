package tn.kine.demo;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("demo")
class DemoRunner implements ApplicationRunner {

    private final DemoDataLoader loader;
    private final String env;

    DemoRunner(DemoDataLoader loader, @Value("${kine.env:dev}") String env) {
        this.loader = loader;
        this.env = env;
    }

    @Override
    public void run(ApplicationArguments args) {
        DemoDataLoader.verifierEnvironnement(env);
        loader.charger();
    }
}
