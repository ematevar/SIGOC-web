package com.sigoc.sigoc_web.infrastructure.controllers;
import com.sigoc.sigoc_web.bootstrap.web.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import static org.junit.jupiter.api.Assertions.*;
class ErroresHttpTest {
 private final GlobalExceptionHandler handler=new GlobalExceptionHandler(null,null);
 @Test void recursoInexistenteConserva404(){
  assertEquals(404,handler.generico(new NoResourceFoundException(HttpMethod.GET,"favicon.ico","/favicon.ico")).getStatusCode().value());
 }
 @Test void metodoIncorrectoConserva405YAllow(){
  var respuesta=handler.generico(new HttpRequestMethodNotSupportedException("DELETE",java.util.List.of("GET")));
  assertEquals(405,respuesta.getStatusCode().value());assertTrue(respuesta.getHeaders().getAllow().contains(HttpMethod.GET));
 }
}
