package com.tenpearls.contactmanagement.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String name;

    @Column(nullable = false, unique = true, length = 100)
    private String email;

    @Column(nullable = false)
    private String password;

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime createdAt;

    @Transient
    private String currentPassword;

    @JsonIgnore
    @Column(nullable = false, columnDefinition = "int default 0")
    @Builder.Default
    private Integer tokenVersion = 0;

    @JsonIgnore
    @OneToMany(mappedBy = "user")
    @Builder.Default
    private List<Contact> contacts = new ArrayList<>();
}
