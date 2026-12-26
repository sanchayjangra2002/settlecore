package com.settlecore.security;
public record AuthPrincipal(String id,String email,String role,String name,String via){
  public boolean isAdmin(){ return "admin".equals(role); }
}
