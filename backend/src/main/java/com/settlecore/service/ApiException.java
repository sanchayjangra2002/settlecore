package com.settlecore.service;
public class ApiException extends RuntimeException {
  public final int status; public final String code;
  public ApiException(int status,String code,String message){ super(message); this.status=status; this.code=code; }
  public static ApiException notFound(String what){ return new ApiException(404,"not_found",what+" not found"); }
  public static ApiException conflict(String msg){ return new ApiException(409,"conflict",msg); }
  public static ApiException invalidTransition(String msg){ return new ApiException(409,"invalid_transition",msg); }
  public static ApiException badRequest(String code,String msg){ return new ApiException(400,code,msg); }
}
