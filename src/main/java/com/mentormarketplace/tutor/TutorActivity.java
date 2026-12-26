package com.mentormarketplace.tutor;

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
import java.time.LocalDate;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/** How many questions a student asked on one day. Kept when the chat itself is deleted. */
@Entity
@Table(name = "tutor_activity", uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "day"}))
public class TutorActivity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User user;

    @Column(name = "day", nullable = false)
    private LocalDate day;

    @Column(nullable = false)
    private int questions;

    protected TutorActivity() {}

    public LocalDate getDay() {
        return day;
    }

    public int getQuestions() {
        return questions;
    }
}
