package com.realrec.mall.config;

import com.realrec.mall.domain.Behavior;
import com.realrec.mall.domain.BehaviorType;
import com.realrec.mall.domain.Product;
import com.realrec.mall.domain.User;
import com.realrec.mall.repo.BehaviorRepository;
import com.realrec.mall.repo.ProductRepository;
import com.realrec.mall.repo.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger LOG = LoggerFactory.getLogger(DataSeeder.class);

    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final BehaviorRepository behaviorRepository;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(ProductRepository productRepository,
                      UserRepository userRepository,
                      BehaviorRepository behaviorRepository,
                      PasswordEncoder passwordEncoder) {
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.behaviorRepository = behaviorRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (productRepository.count() > 0) {
            LOG.info("Seed skipped: products already exist ({} items)", productRepository.count());
            return;
        }
        long start = System.currentTimeMillis();
        List<Product> products = seedProducts();
        List<User> users = seedUsers();
        int behaviors = seedBehaviors(products, users);
        LOG.info("Seeded {} products, {} users, {} behaviors in {} ms",
                products.size(), users.size(), behaviors, System.currentTimeMillis() - start);
    }

    private List<Product> seedProducts() {
        String[][] rows = {
                {"城市通勤双肩包", "commute", "通勤,防泼水,大容量", "189", "269", "16 英寸电脑仓与干湿分离袋，通勤出差一包搞定。"},
                {"轻量折叠晴雨伞", "commute", "便携,防晒", "59", "89", "仅 210g，五折收纳，晴雨两用。"},
                {"头层牛皮通勤卡包", "commute", "极简,收纳", "79", "129", "小身材大容量，可放 6 张卡与少量现金。"},
                {"旅行压缩收纳袋", "commute", "出行,收纳", "49", "79", "三件套压缩设计，行李箱空间立省一半。"},
                {"记忆棉 U 型颈枕", "commute", "旅行,舒适", "69", "99", "慢回弹记忆棉，长途出行也能睡个好觉。"},
                {"防盗贴身腰包", "commute", "轻量,出行", "89", "139", "贴身隐形收纳，护照手机分仓放置。"},
                {"便携电子行李秤", "commute", "旅行,数码", "39", "59", "手提即称，避免机场超重尴尬。"},
                {"真丝眼罩睡眠套装", "commute", "助眠,旅行", "99", "159", "遮光真丝眼罩搭配降噪耳塞，差旅助眠组合。"},
                {"冷萃咖啡液 6 瓶装", "coffee", "冷萃,低酸", "79", "109", "低温慢萃 12 小时，兑水兑奶都好喝。"},
                {"手冲滤纸 100 张", "coffee", "手冲,耗材", "19", "29", "原木浆滤纸，贴合 V60 与常见锥形滤杯。"},
                {"粗陶马克杯 350ml", "coffee", "日式,陶艺", "59", "89", "手工粗陶质感，杯口圆润不割嘴。"},
                {"手摇磨豆机 不锈钢芯", "coffee", "手冲,器具", "169", "239", "六星不锈钢磨芯，粗细可调，便携好收纳。"},
                {"挂耳咖啡 20 包", "coffee", "中深烘,便携", "69", "99", "独立充氮包装，办公室也能喝到现磨风味。"},
                {"双层玻璃杯 300ml", "coffee", "隔热,办公", "49", "79", "双层高硼硅玻璃，热饮不烫手。"},
                {"单枞茶叶罐", "coffee", "密封,乌龙", "89", "129", "双层密封圈，避光防潮，适合乌龙与红茶。"},
                {"法压壶 600ml", "coffee", "手冲,法压", "129", "189", "四层滤网，三分钟压出一壶顺滑咖啡。"},
                {"便携榨汁杯 350ml", "kitchen", "无线,便携", "129", "199", "USB-C 充电，六叶刀头，30 秒鲜榨。"},
                {"迷你电饭煲 1.2L", "kitchen", "一人食,预约", "199", "299", "适合 1-2 人，24 小时预约与保温。"},
                {"三明治早餐机", "kitchen", "双盘,速热", "159", "239", "双盘可拆洗，三分钟完成热压早餐。"},
                {"恒温电热水杯 400ml", "kitchen", "保温,办公", "189", "269", "四档控温，办公室随时喝到温水。"},
                {"玻璃食物密封罐", "kitchen", "收纳,保鲜", "69", "99", "三件套可叠放，谷物咖啡豆都能装。"},
                {"硅胶厨具套装 6 件", "kitchen", "不粘,耐高温", "89", "139", "食品级硅胶，不伤锅，耐 230℃。"},
                {"机械厨房计时器", "kitchen", "复古,计时", "29", "49", "无需电池，机械旋拧，烘焙计时好用。"},
                {"折叠沥水篮", "kitchen", "沥水,省空间", "39", "59", "可折叠收纳，洗菜洗果一篮搞定。"},
                {"桌面收纳托盘", "home", "桌面,收纳", "69", "99", "胡桃木纹理，钥匙耳机随手归位。"},
                {"桌面绿植套装", "home", "绿植,治愈", "59", "89", "三盆耐阴小绿植，给桌面一点呼吸感。"},
                {"抽屉分隔收纳盒", "home", "收纳,抽屉", "49", "79", "六件套自由组合，内衣袜子分区收纳。"},
                {"雪松香薰蜡烛", "home", "香薰,助眠", "79", "119", "天然大豆蜡，木质调雪松香气。"},
                {"棉麻抱枕套", "home", "家居,棉麻", "39", "59", "45×45cm 通用尺寸，粗织棉麻肌理。"},
                {"免打孔壁挂置物架", "home", "浴室,收纳", "89", "139", "免打孔安装，浴室厨房都能用。"},
                {"可折叠衣物收纳箱", "home", "收纳,防尘", "59", "89", "66L 大容量，换季衣物防尘收纳。"},
                {"充电式床头小夜灯", "home", "暖光,触控", "69", "109", "三档暖光，轻触开关，起夜不刺眼。"},
                {"折叠骑行头盔", "sport", "轻量,透气", "199", "299", "一体成型，18 个通风孔，轻量不压头。"},
                {"速干运动毛巾", "sport", "吸汗,速干", "39", "59", "超细纤维，健身房与户外都适用。"},
                {"轻量便携雨披", "sport", "户外,防水", "49", "79", "可收纳进小袋，徒步骑行应急防雨。"},
                {"天然橡胶瑜伽垫", "sport", "防滑,瑜伽", "129", "189", "5mm 天然橡胶，双面防滑纹理。"},
                {"大容量运动水壶 1L", "sport", "运动,便携", "59", "89", "一键开盖，运动补水不用停。"},
                {"钢丝跳绳 可调节", "sport", "燃脂,训练", "29", "49", "轴承顺滑，绳长可调，室内燃脂。"},
                {"专业护膝 一对", "sport", "支撑,跑步", "79", "119", "髌骨支撑结构，跑步登山更安心。"},
                {"无线机械键盘 87 键", "digital", "办公,客制化", "299", "399", "三模连接，热插拔轴座，桌面更清爽。"},
                {"轻音蓝牙鼠标", "digital", "办公,无线", "99", "149", "静音微动，人体工学弧度，长时间办公不累。"},
                {"铝合金桌面手机支架", "digital", "折叠,办公", "49", "79", "角度可调，折叠后仅手掌大小。"},
                {"65W 氮化镓充电器", "digital", "双口,便携", "129", "189", "一个充电头搞定手机与轻薄本。"},
                {"20000mAh 移动电源", "digital", "快充,出行", "159", "229", "双向快充，可上飞机，出差不断电。"},
                {"主动降噪蓝牙耳机", "digital", "通勤,降噪", "399", "599", "42dB 主动降噪，通勤地铁更安静。"},
                {"铝合金笔记本支架", "digital", "散热,折叠", "89", "139", "六档高度，抬高屏幕，颈椎更舒服。"},
                {"声波电动牙刷", "care", "三档,IPX7", "129", "199", "三档清洁模式，全身水洗，续航 30 天。"},
                {"便携电动剃须刀", "care", "旅行,快充", "159", "239", "磁吸刀头，Type-C 快充，差旅便携。"},
                {"氨基酸洗面奶 150ml", "care", "温和,清洁", "59", "89", "氨基酸表活，洗后不紧绷。"},
                {"乳木果护手霜 50ml", "care", "滋润,便携", "29", "49", "高含量乳木果油，秋冬随身滋润。"},
                {"气垫按摩梳", "care", "便携,顺发", "49", "79", "软垫气囊，一梳到底不拉扯。"},
                {"浓缩洗衣凝珠 30 颗", "care", "留香,清洁", "39", "59", "一颗一桶，留香持久，机洗方便。"},
                {"衣物除味喷雾 100ml", "care", "火锅,除味", "29", "49", "吃完火锅喷一喷，衣物清新不尴尬。"},
                {"瓦楞纸猫抓板", "pet", "耐磨,可替换", "39", "59", "高密度瓦楞纸，可替换内芯，减少掉屑。"},
                {"宠物自动饮水机 2L", "pet", "静音,过滤", "99", "149", "循环活水，三重过滤，夜间静音。"},
                {"冻干鸡肉猫粮 1kg", "pet", "高蛋白,无谷", "129", "189", "鲜鸡肉冻干双拼，营养均衡。"},
                {"反光狗狗牵引绳", "pet", "夜间,防爆冲", "59", "89", "反光织带，夜间遛狗更安全。"},
                {"宠物去浮毛梳", "pet", "一键除毛", "39", "59", "一键退毛，换毛季不再满屋飞毛。"},
                {"半封闭猫窝", "pet", "舒适,保暖", "89", "139", "半封闭设计，可拆洗，秋冬保暖。"},
                {"天然除臭猫砂 6L", "pet", "低尘,结团", "49", "79", "低尘结团，吸附异味，清理更方便。"}
        };

        String[][] categories = {
                {"commute", "通勤出行", "#315C6B"},
                {"coffee", "咖啡茶饮", "#8A5A3B"},
                {"kitchen", "厨房小电", "#B45A3C"},
                {"home", "家居收纳", "#6E7B52"},
                {"sport", "运动户外", "#3F6B4F"},
                {"digital", "数码办公", "#42506B"},
                {"care", "个护清洁", "#7A5B6E"},
                {"pet", "宠物生活", "#A8793F"}
        };

        List<Product> products = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        for (int i = 0; i < rows.length; i++) {
            String[] r = rows[i];
            String key = r[1];
            String category = key;
            String color = "#315C6B";
            for (String[] c : categories) {
                if (c[0].equals(key)) {
                    category = c[1];
                    color = c[2];
                }
            }
            double rating = 4.3 + (i % 7) * 0.1;
            int sales = 120 + (i * 37) % 880;
            products.add(new Product(
                    r[0], key, category, r[2],
                    Double.parseDouble(r[3]), Double.parseDouble(r[4]),
                    r[5], Math.round(rating * 10) / 10.0, sales, color,
                    now.minusDays((rows.length - i) % 30)
            ));
        }
        return productRepository.saveAll(products);
    }

    private List<User> seedUsers() {
        String[] nicknames = {
                "小北", "林然", "陈默", "阿柚", "周周", "江野", "顾言", "苏打", "南栀", "程一",
                "许棠", "鹿鸣", "温言", "白露", "沈青", "叶舟", "唐果", "林深", "陆离", "夏禾",
                "宋岚", "陈屿", "方可", "余温", "何遇", "罗伊", "高原", "谢安", "韩笑", "秦川",
                "沐白", "顾南", "沈星", "苏禾", "程野", "许墨", "林汐", "江晚", "周游", "叶青"
        };
        String[] colors = {"#E23D28", "#315C6B", "#6E7B52", "#8A5A3B", "#7A5B6E", "#42506B", "#A8793F", "#3F6B4F"};
        String hash = passwordEncoder.encode("demo123");
        List<User> users = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        for (int i = 0; i < nicknames.length; i++) {
            String username;
            if (i == 0) {
                username = "demo";
            } else if (i == 1) {
                username = "lin";
            } else if (i == 2) {
                username = "chen";
            } else {
                username = String.format("u%03d", i + 1);
            }
            users.add(new User(username, hash, nicknames[i], colors[i % colors.length],
                    "喜欢慢慢挑，也喜欢被懂。", now.minusDays(30 - i % 20)));
        }
        return userRepository.saveAll(users);
    }

    private int seedBehaviors(List<Product> products, List<User> users) {
        Random random = new Random(42);
        LocalDateTime now = LocalDateTime.now();
        List<Behavior> behaviors = new ArrayList<>();
        String[] keys = {"commute", "coffee", "kitchen", "home", "sport", "digital", "care", "pet"};

        for (int ui = 0; ui < users.size(); ui++) {
            User user = users.get(ui);
            String[] prefer;
            if (ui == 0) {
                prefer = new String[]{"coffee", "commute", "sport"};
            } else if (ui == 1) {
                prefer = new String[]{"home", "coffee", "care"};
            } else if (ui == 2) {
                prefer = new String[]{"digital", "sport", "pet"};
            } else {
                prefer = new String[]{keys[ui % 8], keys[(ui + 3) % 8], keys[(ui + 5) % 8]};
            }

            Set<Long> used = new HashSet<>();
            int count = 13 + random.nextInt(6);
            for (int b = 0; b < count; b++) {
                boolean preferred = random.nextDouble() < 0.7;
                String key = preferred ? prefer[random.nextInt(prefer.length)] : keys[random.nextInt(keys.length)];
                Product product = randomProductByCategory(products, key, random);
                if (product == null || !used.add(product.getId())) {
                    continue;
                }
                BehaviorType type = randomType(random);
                int minutes = 5 + random.nextInt(7 * 24 * 60);
                behaviors.add(new Behavior(user.getId(), product.getId(), type,
                        sourceFor(type, random), now.minusMinutes(minutes)));
            }
        }

        // Make the demo user's recent trail explicit so the home page has a clear story.
        User demo = users.get(0);
        addDemoBehavior(behaviors, demo, products, "冷萃咖啡液 6 瓶装", BehaviorType.FAVORITE, 38);
        addDemoBehavior(behaviors, demo, products, "折叠骑行头盔", BehaviorType.FAVORITE, 95);
        addDemoBehavior(behaviors, demo, products, "城市通勤双肩包", BehaviorType.CLICK, 120);
        addDemoBehavior(behaviors, demo, products, "手冲滤纸 100 张", BehaviorType.CLICK, 260);
        addDemoBehavior(behaviors, demo, products, "桌面收纳托盘", BehaviorType.VIEW, 420);
        addDemoBehavior(behaviors, demo, products, "粗陶马克杯 350ml", BehaviorType.VIEW, 760);

        behaviorRepository.saveAll(behaviors);
        return behaviors.size();
    }

    private void addDemoBehavior(List<Behavior> behaviors, User user, List<Product> products,
                                 String productName, BehaviorType type, int minutesAgo) {
        for (Product p : products) {
            if (p.getName().equals(productName)) {
                behaviors.add(new Behavior(user.getId(), p.getId(), type, "demo",
                        LocalDateTime.now().minusMinutes(minutesAgo)));
                return;
            }
        }
    }

    private Product randomProductByCategory(List<Product> products, String key, Random random) {
        List<Product> pool = new ArrayList<>();
        for (Product p : products) {
            if (p.getCategoryKey().equals(key)) {
                pool.add(p);
            }
        }
        if (pool.isEmpty()) {
            return null;
        }
        return pool.get(random.nextInt(pool.size()));
    }

    private BehaviorType randomType(Random random) {
        double r = random.nextDouble();
        if (r < 0.45) {
            return BehaviorType.VIEW;
        }
        if (r < 0.77) {
            return BehaviorType.CLICK;
        }
        if (r < 0.93) {
            return BehaviorType.FAVORITE;
        }
        return BehaviorType.DISLIKE;
    }

    private String sourceFor(BehaviorType type, Random random) {
        if (type == BehaviorType.FAVORITE) {
            return "detail";
        }
        String[] sources = {"home", "detail", "search", "category"};
        return sources[random.nextInt(sources.length)];
    }
}
