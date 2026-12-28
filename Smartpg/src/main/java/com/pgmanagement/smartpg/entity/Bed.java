package com.pgmanagement.smartpg.entity;

import com.pgmanagement.smartpg.exception.BadRequestException;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "beds", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"room_id", "bed_code"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Bed extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id", nullable = false)
    private Room room;

    @Column(name = "bed_code", nullable = false, length = 20)
    private String bedCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private BedStatus status = BedStatus.AVAILABLE;

    public void occupy() {
        if (this.status != BedStatus.AVAILABLE && this.status != BedStatus.RESERVED) {
            throw new BadRequestException("Selected bed " + this.bedCode + " is currently " + this.status);
        }
        this.status = BedStatus.OCCUPIED;
    }

    public void vacate() {
        this.status = BedStatus.AVAILABLE;
    }

    public void markAvailable() {
        vacate();
    }

    public void changeStatus(BedStatus newStatus) {
        if (this.status == BedStatus.OCCUPIED && newStatus != BedStatus.OCCUPIED) {
            throw new BadRequestException("Cannot manually change status of an OCCUPIED bed. Vacate the tenant first.");
        }
        this.status = newStatus;
    }

    public void updateManualStatus(BedStatus newStatus) {
        changeStatus(newStatus);
    }
}
