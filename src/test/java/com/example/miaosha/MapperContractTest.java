package com.example.miaosha;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Modifier;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

class MapperContractTest {
  @Test
  void xmlBindsEveryMethodIncludingInheritedRepositoryContracts() throws Exception {
    var config = new Configuration();
    var resources =
        new PathMatchingResourcePatternResolver().getResources("classpath*:mapper/**/*.xml");
    assertTrue(resources.length > 0);
    for (var resource : resources) {
      try (var stream = resource.getInputStream()) {
        new XMLMapperBuilder(stream, config, resource.toString(), config.getSqlFragments()).parse();
      }
    }
    assertEquals(resources.length, config.getMapperRegistry().getMappers().size());
    for (var mapper : config.getMapperRegistry().getMappers()) {
      for (var method : mapper.getMethods()) {
        if (!Modifier.isAbstract(method.getModifiers())) continue;
        var id = mapper.getName() + "." + method.getName();
        assertTrue(config.hasStatement(id), id);
        if (method.getParameterCount() > 1)
          for (var arg : method.getParameters()) {
            assertTrue(arg.isNamePresent(), "Compile with -parameters: " + id);
          }
      }
    }
  }
}
