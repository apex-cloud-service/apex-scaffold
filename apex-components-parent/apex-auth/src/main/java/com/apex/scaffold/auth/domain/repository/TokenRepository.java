package com.apex.scaffold.auth.domain.repository;

import com.apex.scaffold.auth.domain.model.entity.TokenEntity;
import com.apex.scaffold.auth.domain.model.vo.TokenEntityPair;
import com.apex.scaffold.auth.domain.model.vo.TokenRotationResult;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Token存储库接口
 * 提供Token实体的响应式数据访问操作
 *
 * @author Apex Scaffold
 * @version 1.0.0
 * @since 1.0.0
 */
public interface TokenRepository {

    /**
     * 保存Token实体
     *
     * @param token Token实体
     * @return 保存后的Token实体
     */
    Mono<TokenEntity> save(TokenEntity token);

    /**
     * 在同一 JDBC 事务中保存新令牌对，与轮换及用户撤销共用用户行锁。
     * @param tokens 已签名、加密的同租户用户令牌记录，不得包含既有记录 ID
     * @return 提交后的记录，含分配的主键
     */
    Mono<TokenEntityPair> savePair(TokenEntityPair tokens);

    /**
     * 锁定用户后核对旧记录，以 CAS 消费旧刷新令牌并插入新令牌对；插入失败全部回滚。
     * 消费重放的全用户撤销提交后返回 REPLAY，调用方再映射为认证失败。
     * @param expectedRefresh 经验签核对的旧刷新记录，仓储再次核对身份、哈希及过期时间
     * @param preparedTokens 事务前完成签名及加密的新令牌记录
     * @return 提交后的轮换或拒绝结果
     */
    Mono<TokenRotationResult> rotateRefreshToken(TokenEntity expectedRefresh, TokenEntityPair preparedTokens);

    /**
     * 在用户锁内重新检查已撤销记录；仅消费原因 token_refresh/token_rotated 触发租户内全用户撤销。
     * @param expectedRefresh 经验签核对的刷新记录
     * @return 安全撤销提交后的 REPLAY 或无写入的 REJECTED
     */
    Mono<TokenRotationResult> checkRefreshReplay(TokenEntity expectedRefresh);

    /**
     * 根据ID查找Token
     *
     * @param id Token ID
     * @return Token实体，如果不存在则返回空Mono
     */
    Mono<TokenEntity> findById(Long id);

    /**
     * 根据访问令牌查找Token
     *
     * @param token 访问令牌字符串
     * @return Token实体，如果不存在则返回空Mono
     */
    Mono<TokenEntity> findByToken(String token);

    /**
     * 根据JTI (JWT ID)查找Token
     *
     * @param jti JWT唯一标识符
     * @return Token实体，如果不存在则返回空Mono
     */
    Mono<TokenEntity> findByJti(String jti);

    /**
     * 根据刷新令牌查找Token
     *
     * @param refreshToken 刷新令牌字符串
     * @return Token实体，如果不存在则返回空Mono
     */
    Mono<TokenEntity> findByRefreshToken(String refreshToken);

    /**
     * 根据用户ID和租户ID查找所有Token
     *
     * @param userId 用户ID
     * @param tenantId 租户ID
     * @return Token实体流
     */
    Flux<TokenEntity> findByUserId(Long userId, String tenantId);

    /**
     * 根据用户ID和租户ID查找所有活跃的Token
     *
     * @param userId 用户ID
     * @param tenantId 租户ID
     * @return 活跃的Token实体流
     */
    Flux<TokenEntity> findActiveByUserId(Long userId, String tenantId);

    /**
     * 更新Token实体
     *
     * @param token 要更新的Token实体
     * @return 更新后的Token实体
     */
    Mono<TokenEntity> update(TokenEntity token);

    /**
     * 根据ID删除Token
     *
     * @param id Token ID
     * @return 删除成功返回true，否则返回false
     */
    Mono<Boolean> deleteById(Long id);

    /**
     * 撤销指定用户和租户的所有Token
     *
     * @param userId 用户ID
     * @param tenantId 租户ID
     * @return 撤销成功返回true，否则返回false
     */
    Mono<Boolean> revokeByUserId(Long userId, String tenantId);

    /**
     * 根据令牌字符串撤销Token
     *
     * @param token 令牌字符串
     * @return 撤销成功返回true，否则返回false
     */
    Mono<Boolean> revokeByToken(String token);

    /**
     * 根据JTI撤销Token
     *
     * @param jti JWT唯一标识符
     * @return 撤销成功返回true，否则返回false
     */
    Mono<Boolean> revokeByJti(String jti);

    /**
     * 根据JTI撤销Token（带原因和操作人）
     *
     * @param jti JWT唯一标识符
     * @param revokedBy 撤销操作人
     * @param reason 撤销原因
     * @return 撤销成功返回true，否则返回false
     */
    Mono<Boolean> revokeByJti(String jti, String revokedBy, String reason);

    /**
     * 撤销指定用户的所有Token（带原因和操作人）
     *
     * @param userId 用户ID
     * @param tenantId 租户ID
     * @param revokedBy 撤销操作人
     * @param reason 撤销原因
     * @return 撤销的Token数量
     */
    Mono<Integer> revokeByUserId(Long userId, String tenantId, String revokedBy, String reason);

    /**
     * 根据Token家族ID撤销所有Token
     *
     * <p>用于Refresh Token轮换安全机制。
     * 当检测到Token Family中的某个Token被重复使用时，
     * 撤销整个Family中的所有Token以防止Token窃取攻击。
     *
     * @param tokenFamily Token家族ID
     * @param revokedBy 撤销操作人
     * @param reason 撤销原因
     * @return 撤销的Token数量
     */
    Mono<Integer> revokeByTokenFamily(String tokenFamily, String revokedBy, String reason);

    /**
     * 检查令牌是否存在
     *
     * @param token 令牌字符串
     * @return 存在返回true，否则返回false
     */
    Mono<Boolean> existsByToken(String token);

    /**
     * 查找所有已过期的Token
     *
     * @return 已过期的Token实体流
     */
    Flux<TokenEntity> findExpiredTokens();

    /**
     * 删除所有已过期的Token
     *
     * @return 删除的Token数量
     */
    Mono<Long> deleteExpiredTokens();

    /**
     * 增量查询已撤销令牌（撤销流，统一认证收口 A3）。
     *
     * <p><b>平台级查询</b>：撤销流面向网关等基础设施消费方，跨租户返回全部已撤销
     * 令牌的 {@code jti}；这是显式设计的受控平台入口，与租户隔离的业务查询路径
     * 分离，仅供内部撤销流端点使用。
     *
     * <p>游标是 {@code (revoked_at, id)} 复合值：返回撤销时间晚于游标时间的记录，以及撤销时间等于
     * 游标时间但主键更大的记录。只按时间比较会在同一秒的撤销数超过单批上限时把剩余记录永久
     * 留在游标之后。
     *
     * @param sinceEpochMillis 撤销时间游标（epoch 毫秒）
     * @param sinceId          同一撤销时间内的主键游标：{@code >= 0} 时按复合游标取（从该主键之后继续），
     *                         {@code < 0} 时只按时间取（旧调用方的兼容语义）
     * @param limit            单批上限（实现收敛到 [1, 1000]）
     * @return 撤销增量（按撤销时间、主键升序）
     */
    reactor.core.publisher.Flux<com.apex.scaffold.auth.domain.model.TokenRevocation> findRevocationsSince(
            long sinceEpochMillis, long sinceId, int limit);
}
