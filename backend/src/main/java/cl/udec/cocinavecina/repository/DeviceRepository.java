package cl.udec.cocinavecina.repository;

import cl.udec.cocinavecina.model.Device;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DeviceRepository extends JpaRepository<Device, Long> {
    Optional<Device> findByPushToken(String pushToken);

    void deleteByPushTokenAndUser_Id(String pushToken, Long userId);

    void deleteByUser_Id(Long userId);

    @Modifying
    @Transactional
    @Query(nativeQuery = true, value = """
        insert into device (user_id, push_token, platform, registered_at)
        values (:userId, :pushToken, 'ANDROID', now())
        on conflict (push_token) do update
        set user_id = excluded.user_id, registered_at = excluded.registered_at
        """)
    void upsert(@Param("userId") Long userId, @Param("pushToken") String pushToken);

    @Query("select d.pushToken from Device d where d.user.id in :userIds")
    List<String> findPushTokensByUserIds(@Param("userIds") Collection<Long> userIds);

    @Modifying
    @Transactional
    @Query("delete from Device d where d.pushToken in :tokens")
    void deleteByPushTokens(@Param("tokens") Collection<String> tokens);
}
