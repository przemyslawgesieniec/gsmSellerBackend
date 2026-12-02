package pl.gesieniec.gsmseller.eventlog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "system_error_log")
class SystemErrorEntry {

    @Id
    private UUID id;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id")
    @OnDelete(action = OnDeleteAction.CASCADE)
    private EventLogEntry event;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String details;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String stackTrace;

    SystemErrorEntry(EventLogEntry event, String details, String stackTrace) {
        this.event = event;
        this.details = details;
        this.stackTrace = stackTrace;
    }
}
