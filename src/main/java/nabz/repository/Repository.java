package nabz.repository;

import java.util.List;

/** Hides how objects are stored and loaded (Pure Fabrication, Low Coupling). */
public interface Repository<T> {
    void save(T entity);

    T findById(int id);

    List<T> findAll();

    void delete(int id);
}
