package com.foodbridge.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(
    name = "ngo_profiles",
    indexes = {
        @Index(name = "idx_ngo_profiles_city", columnList = "city")
    },
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_ngo_profiles_user", columnNames = "user_id"),
        @UniqueConstraint(name = "uk_ngo_profiles_reg", columnNames = "registration_number")
    }
)
public class NgoProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
        name = "user_id",
        nullable = false,
        foreignKey = @ForeignKey(name = "fk_ngo_profiles_user")
    )
    private User user;

    @Column(name = "organization_name", nullable = false, length = 160)
    private String organizationName;

    @Column(name = "registration_number", nullable = false, length = 100)
    private String registrationNumber;

    @Column(nullable = false, length = 255)
    private String address;

    @Column(nullable = false, length = 100)
    private String city;

    @Column(name = "contact_person", nullable = false, length = 120)
    private String contactPerson;

    @Column(name = "capacity_per_day")
    private Integer capacityPerDay;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public String getOrganizationName() {
        return organizationName;
    }

    public void setOrganizationName(String organizationName) {
        this.organizationName = organizationName;
    }

    public String getRegistrationNumber() {
        return registrationNumber;
    }

    public void setRegistrationNumber(String registrationNumber) {
        this.registrationNumber = registrationNumber;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getContactPerson() {
        return contactPerson;
    }

    public void setContactPerson(String contactPerson) {
        this.contactPerson = contactPerson;
    }

    public Integer getCapacityPerDay() {
        return capacityPerDay;
    }

    public void setCapacityPerDay(Integer capacityPerDay) {
        this.capacityPerDay = capacityPerDay;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}

