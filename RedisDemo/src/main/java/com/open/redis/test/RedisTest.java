package com.open.redis.test;

import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import javax.validation.Valid;

import org.redisson.api.RKeys;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.ListOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.open.redis.dto.UserDTO;

import redis.clients.jedis.Jedis;

/**
 * @author cmy
 * @version 1.0
 * @date 2023/4/23 22:54
 * @description Redis缓存测试类
 * <p>
 * Redis 常用的数据结构有哪些？
 * 5 种基础数据结构 ：String（字符串）、List（列表）、Set（集合）、Hash（散列）、Zset（有序集合）。
 * <p>
 * 3 种特殊数据结构 ：HyperLogLogs（基数统计）、Bitmap （位存储）、Geospatial (地理位置)。
 * BitMap（2.2 版新增）：二值状态统计的场景，比如签到、判断用户登陆状态、连续签到用户总数等；
 * HyperLogLog（2.8 版新增）：海量数据基数统计的场景，比如百万级网页 UV 计数等；
 * GEO（3.2 版新增）：存储地理位置信息的场景，比如滴滴叫车；
 * Stream（5.0 版新增）：消息队列，相比于基于 List 类型实现的消息队列，有这两个特有的特性：自动生成全局唯一消息ID，支持以消费组形式消费数据。
 */

@RestController
public class RedisTest {
    /**
     * Spring Boot Data(数据) Redis 中提供了 RedisTemplate 和 StringRedisTemplate；
     * StringRedisTemplate 是 RedisTemplate 的子类，两个方法基本一致，不同之处在于 操作的数据类型不同：
     * <p>
     * RedisTemplate 两个泛型都是 Object，意味着存储的 key 和 value 都可以是一个对象
     * StringRedisTemplate 两个泛型都是 String，意味着存储的 的 key 和 value 都只能是字符串。
     * 注：使用 RedisTemplate 默认是将对象序列化到 Redis 中，所以 放入的对象必须实现对象序列化接口。
     * <p>
     * 注：两者的 数据是不共通的；也就是说 StringRedisTemplate 只能管理 StringRedisTemplate 里面的数据，
     * RedisTemplate 只能管理 RedisTemplate 中的数据。
     * <p>
     * https://docs.spring.io/spring-data/redis/docs/current/api/org/springframework/data/redis/core/RedisTemplate.html
     */
    @Autowired
    private RedisTemplate redisTemplate;

    @Autowired
    private RedissonClient redissonClient;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    public static void main(String[] args) {
        List<Object> objects=null;
        Object pmsSpuSameContentVo = objects.stream().filter(f -> null!=f.toString()).findFirst().orElse(null);
    }

    /**
     * 实现基于 Redis 有序集合（Sorted Set）的分布式限流器
     * @param key Redis 中存储请求记录的键名
     * @param limit 一分钟内允许的最大请求次数
     * @param period 时间周期，单位为秒
     * @return 如果可以发起请求返回 true，否则返回 false
     */
    @GetMapping("/canMakeRequest")
    public Object canMakeRequest(String key, int limit, int period)  {
        /**
         * canMakeRequest 方法：
         * 获取当前时间戳：long currentTime = System.currentTimeMillis() / 1000; 获取当前时间的秒数。
         * 移除过期记录：redisTemplate.opsForZSet().removeRangeByScore(key, 0, currentTime - period); 移除有序集合中分数在 0 到 currentTime - period 之间的元素，即移除过期的请求记录。
         * 获取请求计数：Long count = redisTemplate.opsForZSet().zCard(key); 获取有序集合中的元素数量，即当前时间周期内的请求次数。
         * 判断是否可以请求：如果 count 小于 limit，则将当前时间戳作为成员添加到有序集合中，分数也为当前时间戳，然后返回 true 表示可以发起请求；否则返回 false。
         */
        long currentTime = System.currentTimeMillis() / 1000;
        // 移除 Redis 有序集合中过期的请求记录
        redisTemplate.opsForZSet().removeRangeByScore(key, 0, currentTime - period);
        // 获取当前时间周期内的请求计数
        Long count = redisTemplate.opsForZSet().zCard(key);
        // 检查当前请求计数是否小于最大限制
        if (count != null && count < limit) {
            // 如果小于限制，将当前时间戳添加到 Redis 有序集合中
            redisTemplate.opsForZSet().add(key, String.valueOf(currentTime), currentTime);
            return true;
        }
        return false;
    }


    /**
     * reids全模糊搜索skuNumberRedisson
     */
    @GetMapping("/searchSkuBySkunumberRedisson")
    public Integer searchSkuBySkunumberRedisson(@RequestParam("skuNumber") String skuNumber) {
        //方法1
        long l = System.currentTimeMillis();
        List<Long> idList = new LinkedList<>();
        RKeys redisKeys = redissonClient.getKeys();
        Iterable<String> keysByPattern = redisKeys.getKeysByPattern("skuList:" + "*" + skuNumber + "*",100000);
        for (String s : keysByPattern) {
            String s1 = s.split(":")[1];
            idList.add(Long.valueOf(s1));
            if (idList.size()>100){
                break;
            }
        }
        long l2 = System.currentTimeMillis() - l;
        System.out.println("reids全模糊搜索skuNumber耗时:" + l2);

        return idList.size();
    }


    /**
     * 添加string方法，写入字符串“Hello World!”，然后读取该字符串并返回该字符串
     * https://docs.spring.io/spring-data/redis/docs/current/api/org/springframework/data/redis/core/ValueOperations.html
     * <p>
     * String 类型的应用场景：缓存对象、常规计数、分布式锁setnx、共享 session 信息等
     *
     * @return
     */
    @GetMapping("/string")
    public String stringTest() {
        //TODO 基础操作
        //set(K key, V value, long timeout, TimeUnit unit)
        //设置value和过期timeout时间key
        redisTemplate.opsForValue().set("str", "Hello World!", 60, TimeUnit.SECONDS);
        //获取键为key对应的value
        String str = (String) redisTemplate.opsForValue().get("str");

        //TODO 缓存对象 直接缓存整个对象的JSON

        //TODO 常规计数 redis由于incrby命令可以实现原子性的递增

        //TODO 分布式锁 SET 命令有个 NX 参数可以实现「key不存在才插入」

        //TODO 共享Session信息 Redis对这些Session信息进行统一的存储和管理

        return str;
    }

    /**
     * reids全模糊搜索skuNumber模拟数据
     */
    @GetMapping("/addSkuBySkunumber")
    public Boolean addSkuBySkunumber() {
        for (int i = 0; i < 5000000; i++) {
            redisTemplate.opsForValue().set("skuList:" + i + ":" + "商品sku-红-XL" + i, i);
        }
        return true;
    }

    /**
     * reids全模糊搜索skuNumber
     */
    @GetMapping("/searchSkuBySkunumber")
    public Integer searchSkuBySkunumber(@RequestParam("skuNumber") String skuNumber) {


        //方法1
        //long l = System.currentTimeMillis();
        //Set<String> keys = redisTemplate.keys("*" + skuNumber + "*");
        //if (keys == null || keys.isEmpty()) {
        //    return 0;
        //}
        //long l2 = System.currentTimeMillis() - l;
        //System.out.println("reids全模糊搜索skuNumber耗时:" + l2);
        //List<String> idList = keys.stream()
        //        .map(key -> key.split(":")[1])
        //        .collect(Collectors.toList());
        //long l3 = System.currentTimeMillis() - l;
        //System.out.println("reids全模糊搜索skuNumber，取出id耗时:" + l3);
        //return keys.size();

        //方法2
        long l = System.currentTimeMillis();
        Set<String> keys = new HashSet<>();
        //获取RedisTemplate中用于序列化 Redis 键的序列化器。在与 Redis 进行交互时，需要对键进行序列化和反序列化操作。
        RedisSerializer serializer = redisTemplate.getKeySerializer();
        //创建ScanOptions对象来配置SCAN命令的搜索参数。
        //.match("skuList:" + "*" + skuNumber + "*")指定了搜索的模式。这个模式表示要查找以 “skuList:” 开头，并且后续部分包含skuNumber的键。例如，如果skuNumber是 “123”，那么会查找类似 “skuList:abc123”、“skuList:123def” 等的键。
        //.count(100000)设置了每次扫描时预期返回的键的数量上限。这里设置为 100000 是一个较大的值，实际返回的数量可能会小于这个值。
        //.build()构建最终的ScanOptions对象。
        ScanOptions scanOptions = ScanOptions.scanOptions().match("skuList:" + "*" + skuNumber + "*").count(100000).build();
        //使用RedisTemplate执行SCAN命令，并传入配置好的ScanOptions。
        //connection -> connection.scan(scanOptions)是一个 lambda 表达式，它接受一个RedisConnection对象，并在该连接上执行SCAN命令，传入scanOptions以指定搜索参数。
        //true参数表示在执行命令后自动释放连接资源。
        //返回的结果是一个Cursor<byte[]>，它代表一个游标，可以遍历搜索到的键。
        Cursor<byte[]> cursor = (Cursor<byte[]>) redisTemplate.execute(connection -> connection.scan(scanOptions), true);
        //当游标还有下一个元素时，进入循环。
        //keys.add(String.valueOf(serializer.deserialize(cursor.next())));在循环中，将游标指向的当前键进行反序列化（使用之前获取的序列化器），并转换为字符串后添加到集合keys中。
        //if (keys.size() > 100) { break; }如果集合中的键数量超过 100 个，就跳出循环，停止搜索。
        while (cursor.hasNext()) {
            Object deserialize = serializer.deserialize(cursor.next());
            keys.add(String.valueOf(deserialize));
            if (keys.size() > 100) {
                break;
            }
        }
        long l2 = System.currentTimeMillis() - l;
        System.out.println("reids全模糊搜索skuNumber耗时:" + l2);
        List<String> idList = keys.stream()
                .map(key -> key.split(":")[1])
                .collect(Collectors.toList());
        long l3 = System.currentTimeMillis() - l;
        System.out.println("reids全模糊搜索skuNumber，取出id耗时:" + l3);
        System.out.println(idList);
        return keys.size();
        //方法2优点

        //三、优点和用途
        //高效搜索：
        //使用SCAN命令进行搜索可以避免一次性加载所有的键到内存中，特别是在 Redis 数据库中存储了大量键的情况下，可以提高搜索的效率，减少内存占用。
        //模糊匹配：
        //通过指定特定的搜索模式，可以实现模糊匹配，查找符合特定条件的键。这种灵活性适用于各种复杂的搜索需求。
        //可控制结果数量：
        //通过设置集合的大小限制，可以控制搜索结果的数量，避免返回过多的键导致性能问题。
        //通用性：
        //这段代码可以在各种 Java 应用程序中与 Redis 进行交互时使用，特别是在需要进行特定模式的键搜索的场景中。

        //四、注意事项
        //搜索模式准确性：
        //确保搜索模式的准确性，以避免错过需要的键或返回不相关的键。在指定搜索模式时，要考虑到可能的键的格式和变化。
        //内存使用：
        //虽然SCAN命令可以减少内存占用，但如果搜索结果仍然很多，集合keys可能会占用一定的内存。在处理大量数据时，需要注意内存限制。
        //分布式环境：
        //如果 Redis 是在分布式环境中部署的，SCAN命令可能需要在多个节点上执行，以确保搜索到所有符合条件的键。同时，需要考虑数据一致性和分布式锁等问题。
        //序列化和反序列化：
        //确保序列化器的正确配置，以便能够正确地序列化和反序列化 Redis 键。不同的序列化方式可能会影响性能和存储大小。
    }

    /**
     * scan方法
     * @param pattern
     * @param count
     * @return https://blog.csdn.net/weixin_58195194/article/details/125530659
     */
    public Set<String> scan(String pattern, int count) {
        Set<String> keys = new HashSet<>();
        RedisSerializer serializer = redisTemplate.getKeySerializer();
        ScanOptions scanOptions = ScanOptions.scanOptions().match(pattern).count(count).build();
        Cursor<byte[]> cursor = (Cursor<byte[]>) redisTemplate.execute(connection -> connection.scan(scanOptions), true);
        while (cursor.hasNext()) {
            keys.add(String.valueOf(serializer.deserialize(cursor.next())));
        }
        return keys;
    }

    /**
     * reids hash全模糊搜索skuNumber模拟数据
     * @return
     */
    @GetMapping("/addHashSkuBySkunumber")
    public Boolean addHashSkuBySkunumber() {
        for (int i = 0; i < 5000000; i++) {
            redisTemplate.opsForHash().put("skuHash:" + "商品sku-红-XL" + i, String.valueOf(i), String.valueOf(i));
        }
        return true;
    }


    /**
     * reids hash全模糊搜索skuNumber
     */
    @GetMapping("/searchHashSkuBySkunumber")
    public Integer searchHashSkuBySkunumber(@RequestParam("skuNumber") String skuNumber) {
        Jedis jedis = null;
        try {
            jedis = new Jedis("localhost", 6379);
            // 方法1
            long startTime = System.currentTimeMillis();
            Set<String> keys = jedis.hkeys(("*" + skuNumber + "*"));
            if (keys == null || keys.isEmpty()) {
                return 0;
            }
            long searchTime = System.currentTimeMillis() - startTime;
            System.out.println("reids全模糊搜索skuNumber耗时: " + searchTime);
            List<String> idList = keys.stream()
                    .map(key -> key.split(":")[1])
                    .collect(Collectors.toList());
            long totalTime = System.currentTimeMillis() - startTime;
            System.out.println("reids全模糊搜索skuNumber，取出 id 耗时: " + totalTime);
            return keys.size();
        } finally {
            if (jedis!= null) {
                jedis.close();
            }
        }
    }



    /**
     * 添加list方法，双向链表，左右添加。
     * https://docs.spring.io/spring-data/redis/docs/current/api/org/springframework/data/redis/core/ListOperations.html
     * <p>
     * List 类型的应用场景：消息队列（但是有两个问题：1. 生产者需要自行实现全局唯一 ID；2. 不能以消费组形式消费数据）等。
     *
     * @return
     */
    @GetMapping("/list")
    public List<String> listTest() {
        //TODO 基础操作
        //Redis 列表具体操作。
        ListOperations<String, String> listOperations = redisTemplate.opsForList();
        //从左边添加
        listOperations.leftPush("list", "left");
        listOperations.leftPush("list", "left1");
        //从右边添加
        listOperations.rightPush("list", "right");
        listOperations.rightPush("list", "right1");

        //获取key对应list区间[i,j]的元素，注：从左边0开始，包头包尾
        List<String> list = listOperations.range("list", 0, 3);

        //TODO 消息队列 保证消息保序、处理重复的消息和保证消息可靠性。
        //TODO Redis2.0引入了发布订阅(pub/sub)解决了List实现消息队列没有广播机制的问题。
        //TODO Redis 5.0 新增加的一个数据结构 Stream 来做消息队列。支持发布/订阅模式、按照消费者组进行消费、消息持久化RDB和AOF。
        //TODO 使用 Redis 来实现消息队列还是有很多欠缺的地方比如消息丢失和堆积问题不好解决。不推荐redis作为消息队列

        //TODO 微博TimeLine: 有人发布微博，用lpush加入时间轴，展示新的列表信息。

        return list;
    }

    /**
     * 添加set方法，去重集合
     * https://docs.spring.io/spring-data/redis/docs/current/api/org/springframework/data/redis/core/SetOperations.html
     * <p>
     * Set类型应用场景：聚合计算（并集、交集、差集）场景，比如点赞、共同关注、抽奖活动等。
     *
     * @return
     */
    @GetMapping("/set")
    public Set<String> setTest() {
        //TODO 基础操作
        SetOperations<String, String> setOperations = redisTemplate.opsForSet();
        //add(K key, V... values) 添加元素
        setOperations.add("set", "Hello");
        setOperations.add("set", "Hello");
        setOperations.add("set", "World!");
        setOperations.add("set", "World!");
        //获取set中的所有元素key
        Set<String> set = setOperations.members("set");

        //TODO 点赞 key 是文章id，value 是用户id

        //TODO 共同关注 Set类型支持交集运算，所以可以用来计算共同关注的好友、公众号等。key 可以是用户id，value 则是已关注的公众号的id

        //TODO 抽奖活动 存储某活动中中奖的用户名 ，Set 类型因为有去重功能，可以保证同一个用户不会中奖两次。key为抽奖活动名，value为员工名称

        return set;
    }

    /**
     * 添加zset方法，有序集合，根据socre默认升序排序
     * https://docs.spring.io/spring-data/redis/docs/current/api/org/springframework/data/redis/core/ZSetOperations.html
     * <p>
     * Zset类型应用场景：排序场景，比如排行榜、电话和姓名排序等。
     *
     * @return
     */
    @GetMapping("/zset")
    public Set<String> zsetTest() {
        //TODO 基础操作
        ZSetOperations<String, String> zSetOperations = redisTemplate.opsForZSet();
        //添加value到 的排序集key，或者如果它已经存在则更新它score。
        zSetOperations.add("zset", "Hello", 1);
        zSetOperations.add("zset", "World", 2);
        zSetOperations.add("zset", "Java", 3);

        //range(K key, long start, long end) 获取元素之间 start ，并 end 从有序集合。
        Set<String> zset = zSetOperations.range("zset", 0, 2);

        //TODO 排行榜 学生成绩的排名榜、游戏积分排行榜、视频播放排名、电商系统中商品的销量排名

        //TODO 电话、姓名排序 ZRANGEBYLEX或ZREVRANGEBYLEX可以帮助我们实现电话号码或姓名的排序

        return zset;
    }

    /**
     * 添加hash方法
     * https://docs.spring.io/spring-data/redis/docs/current/api/org/springframework/data/redis/core/HashOperations.html
     * <p>
     * Hash类型应用场景：缓存对象、购物车等。
     *
     * @return
     */
    @GetMapping("/hash")
    public String hashTest() {
        //TODO 基础操作
        //Redis 映射在哈希上工作的特定操作
        HashOperations<String, String, Object> hashOperations = redisTemplate.opsForHash();
        //put(H key, HK hashKey, HV value) 设置value哈希的hashKey。
        hashOperations.put("key", "hashKey", "Hello");
        //hashKey从处的散列中获取given的值key
        Object s = hashOperations.get("key", "hashKey");
        System.out.println("hashKey从处的散列中获取given的值key" + s);

        //TODO 缓存对象 Hash类型的（key，field， value）的结构与对象的（对象id， 属性， 值）的结构相似

        //TODO 购物车 以用户id为 key，商品id为field，商品数量为value，恰好构成了购物车的3个要素

        Map<String, Object> queryTheCostPriceOfNewAndOld0 = hashOperations.entries("queryTheCostPriceOfNewAndOld0");
        System.out.println("==============="+queryTheCostPriceOfNewAndOld0.size());
        queryTheCostPriceOfNewAndOld0.forEach((k,v)->{
            System.out.println(k+"============="+v.toString());
        });

        return s.toString();
    }

    /**
     * 字符串中包含数字个数
     * @param str
     * @return
     */
    public static Integer stringNumberLength(String str){
        int count = 0;
        for (int i = 0; i < str.length(); i++) {
            if (Character.isDigit(str.charAt(i))) {
                count++;
            }
        }
        return count;
    }

    /**
     * 将originalMap集合拆成numPartitions份
     * @param originalMap
     * @param numPartitions
     * @param <K>
     * @param <V>
     * @return
     */
    public static <K, V> List<Map<K, V>> partitionMap(Map<K, V> originalMap, int numPartitions) {
        return IntStream.range(0, numPartitions)
                .mapToObj(i -> originalMap.entrySet().stream()
                        .skip((long) i * originalMap.size() / numPartitions)
                        .limit((originalMap.size() + (i == numPartitions - 1? 0 : numPartitions - 1)) / numPartitions)
                        .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue)))
                .collect(Collectors.toList());
    }
    
    /**
     * 新增用户
     * @param userDTO 用户DTO
     * @return 新增结果
     */
    @PostMapping("/user")
    public String addUser(@Valid @RequestBody UserDTO userDTO) {
        // 生成用户ID
        Long userId = System.currentTimeMillis();
        userDTO.setId(userId);
        
        // 将用户信息存储到Redis
        String userKey = "user:" + userId;
        redisTemplate.opsForHash().put(userKey, "id", userId.toString());
        redisTemplate.opsForHash().put(userKey, "username", userDTO.getUsername());
        redisTemplate.opsForHash().put(userKey, "password", userDTO.getPassword());
        redisTemplate.opsForHash().put(userKey, "email", userDTO.getEmail());
        redisTemplate.opsForHash().put(userKey, "phone", userDTO.getPhone());
        
        // 设置过期时间为1小时
        redisTemplate.expire(userKey, 1, TimeUnit.HOURS);
        
        return "用户添加成功，用户ID：" + userId;
    }
    
    /**
     * 查询用户
     * @param userId 用户ID
     * @return 用户信息
     */
    @GetMapping("/user")
    public UserDTO getUser(@RequestParam("userId") Long userId) {
        String userKey = "user:" + userId;
        
        // 从Redis获取用户信息
        Map<Object, Object> userMap = redisTemplate.opsForHash().entries(userKey);
        
        if (userMap.isEmpty()) {
            return null;
        }
        
        // 构建UserDTO对象
        UserDTO userDTO = new UserDTO();
        userDTO.setId(Long.valueOf(userMap.get("id").toString()));
        userDTO.setUsername(userMap.get("username").toString());
        userDTO.setPassword(userMap.get("password").toString());
        userDTO.setEmail(userMap.get("email").toString());
        userDTO.setPhone(userMap.get("phone").toString());
        
        return userDTO;
    }
}