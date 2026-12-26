package com.settlecore.domain;
import jakarta.persistence.*; import java.time.Instant;
@Entity @Table(name="merchants")
public class Merchant {
  @Id public String id; public String name;
  @Column(unique=true,nullable=false) public String email;
  @Column(name="password_hash",nullable=false) public String passwordHash;
  public String role = "admin"; @Column(name="created_at") public Instant createdAt;
  public Merchant(){} public Merchant(String id,String name,String email,String hash,String role){this.id=id;this.name=name;this.email=email;this.passwordHash=hash;this.role=role;this.createdAt=Instant.now();}
}
