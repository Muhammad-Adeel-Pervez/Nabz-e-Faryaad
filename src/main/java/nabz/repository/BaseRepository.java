package nabz.repository;

import nabz.domain.IdGenerator;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Common code for all repositories. It keeps the loaded objects in memory (records)
 * and writes every change to the database. Each child only says HOW to read and write
 * its own table (Template Method).
 */
public abstract class BaseRepository<T> implements Repository<T> {
    protected final DataSource dataSource;
    protected final Map<Integer, T> records = new LinkedHashMap<>();

    protected BaseRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /** The primary key of the object. */
    protected abstract int idOf(T entity);

    /** Writes the object (and the parts it owns) to the database: update or insert. */
    protected abstract void persist(T entity);

    /** Deletes the object from the database. */
    protected abstract void remove(int id);

    /** Reads all rows of the table into the records map. */
    public abstract void load();

    @Override
    public void save(T entity) {
        dataSource.transaction(() -> persist(entity));
        records.put(idOf(entity), entity);
    }

    @Override
    public T findById(int id) {
        return records.get(id);
    }

    @Override
    public List<T> findAll() {
        return new ArrayList<>(records.values());
    }

    @Override
    public void delete(int id) {
        dataSource.transaction(() -> remove(id));
        records.remove(id);
    }

    /** Removes the object from memory only (used to undo a change when saving failed). */
    public void evict(int id) {
        records.remove(id);
    }

    /** After loading, new ids must start after the biggest saved id. */
    protected void seedIds(String type) {
        IdGenerator.seed(type, records.keySet().stream().mapToInt(i -> i).max().orElse(0));
    }

    /** Tries UPDATE first. If no row was changed, runs INSERT. */
    protected void upsert(String updateSql, Object[] updateParams, String insertSql, Object[] insertParams) {
        if (dataSource.update(updateSql, updateParams) == 0) {
            dataSource.update(insertSql, insertParams);
        }
    }
}
