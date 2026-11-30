package io.github.pan4ife.eventticketing.domain;

import jakarta.persistence.*;
import java.time.Instant;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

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
    @CreationTimestamp
    private Instant createdAt;

    @Setter
    @UpdateTimestamp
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
