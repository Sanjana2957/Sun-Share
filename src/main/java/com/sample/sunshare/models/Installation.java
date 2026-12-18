
package com.sample.sunshare.models;

import java.util.LinkedHashSet;
import java.util.Set;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "installations")
@Getter
@Setter
@NoArgsConstructor
public class Installation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String installationName;
    private String location;
    private String region;
    private Double capacity;
    private String installationType;
    private Boolean isShared = false;

    @ManyToOne
    @JoinColumn(name = "user_id", nullable = false)
    private User prosumer;

    @ManyToMany
    @JoinTable(
        name = "installation_members",
        joinColumns = @JoinColumn(name = "installation_id"),
        inverseJoinColumns = @JoinColumn(name = "user_id")
    )
    private Set<User> members = new LinkedHashSet<>();
}
