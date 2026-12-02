package com.tridims.splitbill.expense;

import com.tridims.splitbill.group.Participant;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(
        name = "expense_shares",
        uniqueConstraints = @UniqueConstraint(columnNames = {"expense_id", "participant_id"})
)
public class ExpenseShare {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "expense_id", nullable = false)
    private Expense expense;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "participant_id", nullable = false)
    private Participant participant;

    @Column(name = "share_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal shareAmount;

    @Column(name = "split_input", precision = 19, scale = 4)
    private BigDecimal splitInput;

    protected ExpenseShare() {
    }

    public ExpenseShare(Participant participant, BigDecimal shareAmount, BigDecimal splitInput) {
        this.id = UUID.randomUUID();
        this.participant = participant;
        this.shareAmount = shareAmount;
        this.splitInput = splitInput;
    }

    @PrePersist
    void onPrePersist() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
    }

    void setExpense(Expense expense) {
        this.expense = expense;
    }

    public UUID getId() {
        return id;
    }

    public Expense getExpense() {
        return expense;
    }

    public Participant getParticipant() {
        return participant;
    }

    public BigDecimal getShareAmount() {
        return shareAmount;
    }

    public BigDecimal getSplitInput() {
        return splitInput;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ExpenseShare other)) {
            return false;
        }
        return id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
