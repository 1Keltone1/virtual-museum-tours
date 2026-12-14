package tours.db;

import tours.Exhibit;
import tours.ExhibitPoint;
import tours.Hall;
import tours.MediaType;
import tours.TransitionPoint;
import tours.Tour;
import tours.TourStatus;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Работа с данными через JDBC. Все запросы параметризованы (PreparedStatement).
 * Собирает агрегат Tour из таблиц БД и выполняет изменяющие операции
 * в транзакциях.
 */
public class TourRepository {

    private final Connection connection;

    public TourRepository(Connection connection) {
        this.connection = connection;
    }

    // ------------------------------------------------------------------
    // Чтение: сборка агрегата Tour из БД
    // ------------------------------------------------------------------

    public Tour loadTour(long tourId) throws SQLException {
        Tour tour = loadTourRow(tourId);
        if (tour == null) {
            return null;
        }
        Map<Long, Hall> hallsById = loadHalls(tour);
        loadTransitionPoints(tour, hallsById);
        Map<Long, Exhibit> exhibitsById = loadExhibits(tour);
        loadExhibitPoints(tour, hallsById, exhibitsById);
        loadMediaLinks(tour, exhibitsById);
        return tour;
    }

    public List<Tour> loadAll() throws SQLException {
        List<Long> ids = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT id FROM tour ORDER BY id");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                ids.add(rs.getLong("id"));
            }
        }
        List<Tour> tours = new ArrayList<>();
        for (Long id : ids) {
            tours.add(loadTour(id));
        }
        return tours;
    }

    private Tour loadTourRow(long tourId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT id, title, status, publish_url FROM tour WHERE id = ?")) {
            ps.setLong(1, tourId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                String statusStr = rs.getString("status");
                TourStatus status = statusStr != null ? TourStatus.valueOf(statusStr) : TourStatus.DRAFT;
                // Используем новый конструктор, который мы добавили в Tour.java
                return new Tour(
                        rs.getLong("id"),
                        rs.getString("title"),
                        status,
                        rs.getString("publish_url")
                );
            }
        }
    }

    private Map<Long, Hall> loadHalls(Tour tour) throws SQLException {
        Map<Long, Hall> hallsById = new HashMap<>();
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT id, name, panorama_url, panorama_ext, panorama_width, panorama_height " +
                        "FROM hall WHERE tour_id = ? ORDER BY id")) {
            ps.setLong(1, tour.getTourId()); // Исправлено: getId() -> getTourId()
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    // Исправлено: добавлен параметр tour, убраны пробелы в именах столбцов
                    Hall hall = new Hall(
                            rs.getLong("id"),
                            tour,
                            rs.getString("name"),
                            rs.getString("panorama_url"),
                            rs.getInt("panorama_width"),
                            rs.getInt("panorama_height"),
                            rs.getString("panorama_ext")
                    );
                    tour.addHall(hall);
                    hallsById.put(hall.getHallId(), hall); // Исправлено: getId() -> getHallId()
                }
            }
        }
        return hallsById;
    }

    private void loadTransitionPoints(Tour tour, Map<Long, Hall> hallsById) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT p.id, p.hall_id, p.target_hall_id, p.x_coord, p.y_coord " +
                        "FROM transition_point p JOIN hall h ON p.hall_id = h.id " +
                        "WHERE h.tour_id = ? ORDER BY p.id")) {
            ps.setLong(1, tour.getTourId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Hall hall = hallsById.get(rs.getLong("hall_id"));
                    Hall target = hallsById.get(rs.getLong("target_hall_id"));
                    if (target == null) {
                        // Заглушка: тоже требует ссылку на tour
                        target = new Hall(rs.getLong("target_hall_id"), tour, "Несуществующий зал", null, 0, 0, null);
                    }
                    // Исправлено: порядок параметров (pointId, hall, x, y, targetHall)
                    hall.addPoint(new TransitionPoint(
                            rs.getLong("id"),
                            hall,
                            rs.getDouble("x_coord"),
                            rs.getDouble("y_coord"),
                            target
                    ));
                }
            }
        }
    }

    private Map<Long, Exhibit> loadExhibits(Tour tour) throws SQLException {
        Map<Long, Exhibit> exhibitsById = new HashMap<>();
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT id, name, description FROM exhibit WHERE tour_id = ? ORDER BY id")) {
            ps.setLong(1, tour.getTourId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    // Исправлено: добавлен параметр tour
                    Exhibit exhibit = new Exhibit(
                            rs.getLong("id"),
                            tour,
                            rs.getString("name"),
                            rs.getString("description")
                    );
                    tour.addExhibit(exhibit);
                    exhibitsById.put(exhibit.getExhibitId(), exhibit); // Исправлено: getId() -> getExhibitId()
                }
            }
        }
        return exhibitsById;
    }

    private void loadExhibitPoints(Tour tour, Map<Long, Hall> hallsById, Map<Long, Exhibit> exhibitsById) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT ep.id, ep.hall_id, ep.exhibit_id, ep.x_coord, ep.y_coord " +
                        "FROM exhibit_point ep JOIN hall h ON ep.hall_id = h.id " +
                        "WHERE h.tour_id = ? ORDER BY ep.id")) {
            ps.setLong(1, tour.getTourId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Hall hall = hallsById.get(rs.getLong("hall_id"));
                    Exhibit exhibit = exhibitsById.get(rs.getLong("exhibit_id"));
                    if (exhibit == null) {
                        exhibit = new Exhibit(rs.getLong("exhibit_id"), tour, "Несуществующий экспонат", " ");
                    }
                    // Исправлено: порядок параметров (pointId, hall, x, y, exhibit)
                    hall.addPoint(new ExhibitPoint(
                            rs.getLong("id"),
                            hall,
                            rs.getDouble("x_coord"),
                            rs.getDouble("y_coord"),
                            exhibit
                    ));
                }
            }
        }
    }

    private void loadMediaLinks(Tour tour, Map<Long, Exhibit> exhibitsById) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT em.exhibit_id, em.display_order, mf.id, mf.file_url, mf.media_type " +
                        "FROM exhibit_media em " +
                        "JOIN media_file mf ON mf.id = em.media_id " +
                        "JOIN exhibit e ON e.id = em.exhibit_id " +
                        "WHERE e.tour_id = ? ORDER BY em.exhibit_id, em.display_order")) {
            ps.setLong(1, tour.getTourId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Exhibit exhibit = exhibitsById.get(rs.getLong("exhibit_id"));
                    MediaFileRef ref = new MediaFileRef(
                            rs.getLong("id"),
                            rs.getString("file_url"),
                            rs.getString("media_type")
                    );
                    exhibit.addMedia(ref.toMediaFile(), rs.getInt("display_order"));
                }
            }
        }
    }

    private record MediaFileRef(long id, String fileUrl, String mediaType) {
        tours.MediaFile toMediaFile() {
            return new tours.MediaFile(id, fileUrl, MediaType.valueOf(mediaType));
        }
    }

    // ------------------------------------------------------------------
    // Изменение: транзакционные операции
    // ------------------------------------------------------------------

    public void publishTour(long tourId, String publishUrl) throws SQLException {
        boolean oldAutoCommit = connection.getAutoCommit();
        connection.setAutoCommit(false);
        String sql = "UPDATE tour SET status = 'PUBLISHED', publish_url = ? WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, publishUrl);
            ps.setLong(2, tourId);
            int updated = ps.executeUpdate();
            if (updated != 1) {
                throw new SQLException("Тур id=" + tourId + " не найден, изменения отменены");
            }
            connection.commit();
        } catch (SQLException e) {
            connection.rollback();
            throw e;
        } finally {
            connection.setAutoCommit(oldAutoCommit);
        }
    }

    public long addHallWithTransition(long tourId, String name, String panoramaUrl,
                                      String ext, int width, int height,
                                      long targetHallId) throws SQLException {
        boolean oldAutoCommit = connection.getAutoCommit();
        connection.setAutoCommit(false);
        try {
            long hallId;
            try (PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO hall (tour_id, name, panorama_url, panorama_ext, " +
                            "panorama_width, panorama_height) VALUES (?, ?, ?, ?, ?, ?) " +
                            "RETURNING id")) {
                ps.setLong(1, tourId);
                ps.setString(2, name);
                ps.setString(3, panoramaUrl);
                ps.setString(4, ext);
                ps.setInt(5, width);
                ps.setInt(6, height);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        throw new SQLException("Не удалось создать зал");
                    }
                    hallId = rs.getLong(1);
                }
            }
            try (PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO transition_point (hall_id, target_hall_id, x_coord, y_coord) " +
                            "VALUES (?, ?, ?, ?)")) {
                ps.setLong(1, hallId);
                ps.setLong(2, targetHallId);
                ps.setDouble(3, 70.0);
                ps.setDouble(4, 50.0);
                ps.executeUpdate();
            }
            connection.commit();
            return hallId;
        } catch (SQLException e) {
            connection.rollback();
            throw e;
        } finally {
            connection.setAutoCommit(oldAutoCommit);
        }
    }
}