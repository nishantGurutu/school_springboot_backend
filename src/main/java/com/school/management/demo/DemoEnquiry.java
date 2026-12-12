package com.school.management.demo;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity @Getter @Setter
@Table(name="demo_enquiries", uniqueConstraints=@UniqueConstraint(name="uk_demo_email_date_time",columnNames={"email","preferred_date","preferred_time"}),
    indexes={@Index(name="idx_demo_created",columnList="createdAt"),@Index(name="idx_demo_status",columnList="status")})
public class DemoEnquiry {
    @Id private String id=UUID.randomUUID().toString();
    @Column(nullable=false,length=120) private String name;
    @Column(nullable=false,length=120) private String school;
    @Column(nullable=false,length=180) private String email;
    @Column(nullable=false,length=24) private String phone;
    @Column(nullable=false,length=120) private String city;
    @Column(nullable=false,length=30) private String students;
    @Column(name="preferred_date",nullable=false) private LocalDate date;
    @Column(name="preferred_time",nullable=false,length=5) private String time;
    @Column(length=1500) private String message;
    @Column(nullable=false,length=20) private String status="new";
    @Column(length=2000) private String supportNotes="";
    @Column(nullable=false) private boolean consent;
    @Column(nullable=false,updatable=false) private Instant createdAt=Instant.now();
    private Instant updatedAt;
    private String updatedBy;
    @Version private Long version;
}
