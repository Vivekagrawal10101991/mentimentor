package com.mentormarketplace.progress;

import com.mentormarketplace.booking.model.Booking;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/** What the mentor thought of the student in one class: five points, each from 1 to 5. */
@Entity
@Table(name = "class_feedback")
public class ClassFeedback {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "booking_id", nullable = false, unique = true, updatable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Booking booking;

    @Column(nullable = false)
    private int attention;

    @Column(nullable = false)
    private int understanding;

    @Column(nullable = false)
    private int participation;

    @Column(nullable = false)
    private int homework;

    @Column(nullable = false)
    private int punctuality;

    @Column(nullable = false, length = 1000)
    private String comment;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected ClassFeedback() {}

    public ClassFeedback(Booking booking) {
        this.booking = booking;
    }

    public void rate(FeedbackDtos.Ratings ratings, String comment) {
        attention = ratings.attention();
        understanding = ratings.understanding();
        participation = ratings.participation();
        homework = ratings.homework();
        punctuality = ratings.punctuality();
        this.comment = comment;
    }

    public FeedbackDtos.Ratings getRatings() {
        return new FeedbackDtos.Ratings(attention, understanding, participation, homework, punctuality);
    }

    public Booking getBooking() {
        return booking;
    }

    public String getComment() {
        return comment;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
