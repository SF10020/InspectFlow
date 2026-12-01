package sv.edu.ues.inspectflow.api.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.util.UUID;

/** Punto de control (pregunta) de una plantilla. Nunca se borra físicamente. */
@Entity
@Table(name = "questions")
public class Question {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "template_id", nullable = false)
    private InspectionTemplate template;

    @Column(nullable = false, length = 255)
    private String text;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false)
    private boolean required = true;

    @Column(nullable = false)
    private boolean deleted;

    protected Question() {
    }

    public Question(UUID id, InspectionTemplate template) {
        this.id = id;
        this.template = template;
    }

    public UUID getId() {
        return id;
    }

    public InspectionTemplate getTemplate() {
        return template;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    public int getPosition() {
        return position;
    }

    public void setPosition(int position) {
        this.position = position;
    }

    public boolean isRequired() {
        return required;
    }

    public void setRequired(boolean required) {
        this.required = required;
    }

    public boolean isDeleted() {
        return deleted;
    }

    public void setDeleted(boolean deleted) {
        this.deleted = deleted;
    }
}
