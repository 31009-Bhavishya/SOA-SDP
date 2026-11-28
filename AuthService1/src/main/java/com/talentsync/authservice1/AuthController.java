package com.talentsync.authservice1;
import jakarta.persistence.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.http.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.web.bind.annotation.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
@Entity @Table(name="users")
class UserAccount {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 @Column(nullable=false) public String fullName;
 @Column(nullable=false,unique=true) public String email;
 @Column(nullable=false) public String passwordHash;
 @Column(nullable=false) public String role;
 public LocalDateTime createdAt=LocalDateTime.now();
}
interface UserRepo extends JpaRepository<UserAccount,Long>{Optional<UserAccount> findByEmail(String email);}
@RestController @RequestMapping("/api/auth")
public class AuthController {
 private final UserRepo repo;
 private final PasswordEncoder encoder;
 private final JwtEncoder jwtEncoder;
 public AuthController(UserRepo repo, PasswordEncoder encoder, JwtEncoder jwtEncoder){
  this.repo=repo;this.encoder=encoder;this.jwtEncoder=jwtEncoder;
 }
 @PostMapping("/register") public ResponseEntity<?> register(@RequestBody Map<String,String> b){
  String name=value(b,"fullName","").trim(), email=value(b,"email","").trim().toLowerCase(Locale.ROOT), pass=value(b,"password","");
  String role=value(b,"role","CANDIDATE").trim().toUpperCase(Locale.ROOT);
  if(name.isBlank()||email.isBlank()||!email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")||pass.length()<8||pass.getBytes(StandardCharsets.UTF_8).length>72)
   return ResponseEntity.badRequest().body(Map.of("message","A valid name and email and a password of at least 8 characters that fits bcrypt are required."));
  if(!Set.of("CANDIDATE","RECRUITER").contains(role))
   return ResponseEntity.badRequest().body(Map.of("message","Role must be CANDIDATE or RECRUITER."));
  if(repo.findByEmail(email).isPresent())return ResponseEntity.status(409).body(Map.of("message","Email already registered."));
  UserAccount u=new UserAccount();u.fullName=name;u.email=email;u.passwordHash=encoder.encode(pass);u.role=role;repo.save(u);
  return ResponseEntity.status(201).body(Map.of("message","Registration successful","id",u.id,"fullName",u.fullName,"email",u.email,"role",u.role));
 }
 @PostMapping("/login") public ResponseEntity<?> login(@RequestBody Map<String,String>b){
  String email=value(b,"email","").trim().toLowerCase(Locale.ROOT),pass=value(b,"password","");
  Optional<UserAccount> o=repo.findByEmail(email);
  if(pass.getBytes(StandardCharsets.UTF_8).length>72||o.isEmpty()||!encoder.matches(pass,o.get().passwordHash))
   return ResponseEntity.status(401).body(Map.of("message","Invalid email or password."));
  UserAccount u=o.get();
  Instant issuedAt=Instant.now();
  Instant expiresAt=issuedAt.plus(12,ChronoUnit.HOURS);
  JwtClaimsSet claims=JwtClaimsSet.builder()
   .issuer("talentsync-auth")
   .issuedAt(issuedAt)
   .expiresAt(expiresAt)
   .subject(u.email)
   .claim("userId",u.id)
   .claim("fullName",u.fullName)
   .claim("roles",List.of(u.role))
   .build();
  String token=jwtEncoder.encode(JwtEncoderParameters.from(
   JwsHeader.with(MacAlgorithm.HS256).build(),claims)).getTokenValue();
  return ResponseEntity.ok(Map.of("message","Login successful","id",u.id,"fullName",u.fullName,
   "email",u.email,"role",u.role,"token",token,"expiresAt",expiresAt.toString()));
 }

 private static String value(Map<String,String> body,String key,String fallback){
  if(body==null)return fallback;
  String value=body.get(key);
  return value==null?fallback:value;
 }
}
