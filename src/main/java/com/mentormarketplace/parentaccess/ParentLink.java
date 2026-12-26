package com.mentormarketplace.parentaccess;

import com.mentormarketplace.user.model.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/** Lets one parent see one student's dashboard and payments. */
@Entity
@Table(name = "parent_links", uniqueConstraints = @UniqueConstraint(columnNames = {"student_id", "parent_id"}))
public class ParentLink {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", nullable = false, updatable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User student;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id", nullable = false, updatable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private ParentAccount parent;

    /** What the student calls them, such as "Mother". */
    @Column(nullable = false, length = 64)
    private String name;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected ParentLink() {}

    public ParentLink(User student, ParentAccount parent, String name) {
        this.student = student;
        this.parent = parent;
        this.name = name;
    }

    public Long getId() {
        return id;
    }

    public User getStudent() {
        return student;
    }

    public ParentAccount getParent() {
        return parent;
    }

    public String getName() {
        return name;
    }
}
