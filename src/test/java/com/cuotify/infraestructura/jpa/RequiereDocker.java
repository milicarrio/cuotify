package com.cuotify.infraestructura.jpa;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.junit.jupiter.api.extension.ConditionEvaluationResult;
import org.junit.jupiter.api.extension.ExecutionCondition;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.testcontainers.DockerClientFactory;

/**
 * Para tests que levantan contenedores. En una máquina sin Docker andando se
 * saltean, para que {@code mvnw test} funcione igual. En el CI no: ahí la
 * variable {@code CI} existe y el test corre siempre, así que si faltara Docker
 * fallaría en vez de saltearse sin que nadie lo note.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@ExtendWith(RequiereDocker.Condicion.class)
@interface RequiereDocker {

    class Condicion implements ExecutionCondition {

        @Override
        public ConditionEvaluationResult evaluateExecutionCondition(ExtensionContext context) {
            if (System.getenv("CI") != null) {
                return ConditionEvaluationResult.enabled("en el CI corre siempre");
            }
            return DockerClientFactory.instance().isDockerAvailable()
                    ? ConditionEvaluationResult.enabled("Docker disponible")
                    : ConditionEvaluationResult.disabled("Docker no está andando: se saltean los tests con PostgreSQL");
        }
    }
}
