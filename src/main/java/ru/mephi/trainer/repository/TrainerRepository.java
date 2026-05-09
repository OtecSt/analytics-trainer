package ru.mephi.trainer.repository;

import org.jdbi.v3.core.Handle;
import ru.mephi.trainer.domain.Trainer;

import java.util.List;
import java.util.Optional;

public class TrainerRepository {

    public List<Trainer> findAll(Handle h) {
        return h.createQuery("SELECT * FROM trainers ORDER BY position, id")
                .map(RowMappers.trainer())
                .list();
    }

    public Optional<Trainer> findById(Handle h, long id) {
        return h.createQuery("SELECT * FROM trainers WHERE id = :id")
                .bind("id", id)
                .map(RowMappers.trainer())
                .findOne();
    }

    public Optional<Trainer> findBySlug(Handle h, String slug) {
        return h.createQuery("SELECT * FROM trainers WHERE slug = :s")
                .bind("s", slug)
                .map(RowMappers.trainer())
                .findOne();
    }
}
