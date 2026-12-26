package com.settlecore.controller;
import com.settlecore.service.ApiException;
import org.springframework.http.*; import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*; import java.util.*;
@RestControllerAdvice
public class GlobalErrorHandler {
  @ExceptionHandler(ApiException.class)
  ResponseEntity<?> api(ApiException e){ return body(e.status,e.code,e.getMessage()); }
  @ExceptionHandler(MethodArgumentNotValidException.class)
  ResponseEntity<?> validation(MethodArgumentNotValidException e){
    String msg=e.getBindingResult().getFieldErrors().stream()
      .map(f->f.getField()+": "+f.getDefaultMessage()).reduce((a,b)->a+"; "+b).orElse("Validation failed");
    return body(400,"validation_error",msg);
  }
  @ExceptionHandler(Exception.class)
  ResponseEntity<?> other(Exception e){ return body(500,"internal_error",e.getMessage()==null?"Internal error":e.getMessage()); }
  private ResponseEntity<?> body(int status,String code,String message){
    return ResponseEntity.status(status).body(Map.of("error",Map.of("code",code,"message",message)));
  }
}
