package com.faceconnect.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
abstract class UserDao {

    @Query(
        "SELECT users.*, EXISTS(SELECT 1 FROM face_templates t WHERE t.userId = users.id) AS faceEnrolled " +
            "FROM users ORDER BY firstName COLLATE NOCASE, lastName COLLATE NOCASE"
    )
    abstract fun observeUsers(): Flow<List<UserWithFace>>

    @Query("SELECT * FROM users WHERE username = :username COLLATE NOCASE LIMIT 1")
    abstract suspend fun findByUsername(username: String): UserEntity?

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    abstract suspend fun findById(id: String): UserEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM face_templates WHERE userId = :userId)")
    abstract suspend fun hasFaceTemplate(userId: String): Boolean

    /** Face search gallery: only users who consented to being found by face. */
    @Query(
        "SELECT t.* FROM face_templates t INNER JOIN users u ON u.id = t.userId " +
            "WHERE u.faceSearchConsent = 1"
    )
    abstract suspend fun searchableTemplates(): List<FaceTemplateEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    abstract suspend fun insertUser(user: UserEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertFaceTemplate(template: FaceTemplateEntity)

    @Update
    abstract suspend fun updateUser(user: UserEntity)

    @Query("UPDATE users SET faceSearchConsent = :enabled WHERE id = :userId")
    abstract suspend fun setFaceSearchConsent(userId: String, enabled: Boolean)

    @Query("DELETE FROM face_templates WHERE userId = :userId")
    abstract suspend fun deleteFaceTemplate(userId: String)

    @Query("UPDATE users SET faceSearchConsent = 0, faceLoginConsent = 0 WHERE id = :userId")
    abstract suspend fun clearFaceConsents(userId: String)

    /** Withdraws face consent and permanently deletes the encrypted face template. */
    @Transaction
    open suspend fun deleteFaceData(userId: String) {
        deleteFaceTemplate(userId)
        clearFaceConsents(userId)
    }

    // ---- Likes ----

    @Query("SELECT COUNT(*) FROM likes WHERE likedId = :userId")
    abstract fun observeLikeCount(userId: String): Flow<Int>

    @Query("SELECT EXISTS(SELECT 1 FROM likes WHERE likerId = :likerId AND likedId = :likedId)")
    abstract fun observeIsLiked(likerId: String, likedId: String): Flow<Boolean>

    @Query("SELECT EXISTS(SELECT 1 FROM likes WHERE likerId = :likerId AND likedId = :likedId)")
    abstract suspend fun isLiked(likerId: String, likedId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertLike(like: LikeEntity)

    @Query("DELETE FROM likes WHERE likerId = :likerId AND likedId = :likedId")
    abstract suspend fun deleteLike(likerId: String, likedId: String)

    @Transaction
    open suspend fun toggleLike(likerId: String, likedId: String) {
        if (isLiked(likerId, likedId)) deleteLike(likerId, likedId)
        else insertLike(LikeEntity(likerId, likedId, System.currentTimeMillis()))
    }

    /** Account and face template are saved together, or not at all. */
    @Transaction
    open suspend fun insertUserWithTemplate(user: UserEntity, template: FaceTemplateEntity?) {
        insertUser(user)
        if (template != null) insertFaceTemplate(template)
    }
}
