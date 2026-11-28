package io.github.pan4ife.eventticketing.domain;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "users")
@Getter
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Setter
    private String email;

    @Setter
    private String firstName;

    @Setter
    private String lastName;

    @Setter
    private String passwordHash;

    @Setter
    private Instant createdAt;

    @Setter
    private Instant updatedAt;

    @Setter
    private String preferredLanguage;

    @Setter
    @Enumerated(EnumType.STRING)
    private Role role;

    @Setter
    @Enumerated(EnumType.STRING)
    private UserStatus status = UserStatus.ACTIVE;
}
