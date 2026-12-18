-- MySQL 8.4, one-time upgrade from cd02ba4. Back up before applying DDL.
ALTER TABLE khach_hang
 ADD COLUMN birthday DATE,
 ADD COLUMN locked BIT(1),
 ADD COLUMN manager BIT(1),
 ADD COLUMN deadline DATETIME(6),
 ADD COLUMN reset_hash VARCHAR(255),
 ADD COLUMN revision VARCHAR(255);
ALTER TABLE don_hang ADD COLUMN completed DATETIME(6);

CREATE TABLE `category` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(80) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK46ccwnsi9409t36lurvtyljak` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `partner` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKa7jsvq2r4k841xht6cos347uc` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `lot` (
  `expiry` date DEFAULT NULL,
  `made` date DEFAULT NULL,
  `qty` int NOT NULL,
  `cake_id` bigint NOT NULL,
  `cost` bigint NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `supplier_id` bigint DEFAULT NULL,
  `code` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK6cb6pvpuphwcwqgvg2qfocmyr` (`code`),
  KEY `idx_fefo` (`cake_id`,`expiry`,`id`),
  KEY `FKsbgisvaybfa41j3s8psdpa70d` (`supplier_id`),
  CONSTRAINT `FK5991o8vf7k5f4payti8pa0as2` FOREIGN KEY (`cake_id`) REFERENCES `san_pham` (`id`),
  CONSTRAINT `FKsbgisvaybfa41j3s8psdpa70d` FOREIGN KEY (`supplier_id`) REFERENCES `partner` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `voucher` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `purchase_id` bigint DEFAULT NULL,
  `stamp` datetime(6) DEFAULT NULL,
  `actor` varchar(255) DEFAULT NULL,
  `reason` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FK4ran4uws7youk6l5on6jcvplf` (`purchase_id`),
  CONSTRAINT `FK4ran4uws7youk6l5on6jcvplf` FOREIGN KEY (`purchase_id`) REFERENCES `don_hang` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `movement` (
  `delta` int NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `lot_id` bigint DEFAULT NULL,
  `voucher_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FK4ebx0c0r2klyoyk1wbe9wsa4a` (`lot_id`),
  KEY `FKk5qfm1ns9okxh5il6egg0igh3` (`voucher_id`),
  CONSTRAINT `FK4ebx0c0r2klyoyk1wbe9wsa4a` FOREIGN KEY (`lot_id`) REFERENCES `lot` (`id`),
  CONSTRAINT `FKk5qfm1ns9okxh5il6egg0igh3` FOREIGN KEY (`voucher_id`) REFERENCES `voucher` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `cart_item` (
  `quantity` int DEFAULT NULL,
  `cake_id` bigint NOT NULL,
  `customer_id` bigint NOT NULL,
  PRIMARY KEY (`cake_id`,`customer_id`),
  KEY `FKjlbfpphw0lw4y8djysp97cuvb` (`customer_id`),
  CONSTRAINT `FKjlbfpphw0lw4y8djysp97cuvb` FOREIGN KEY (`customer_id`) REFERENCES `khach_hang` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `receipt` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `issued` datetime(6) DEFAULT NULL,
  `purchase_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK5hnjbcitktabwfvvf7yt82q1v` (`purchase_id`),
  CONSTRAINT `FK7a843etw88e1550dnrp2q48ql` FOREIGN KEY (`purchase_id`) REFERENCES `don_hang` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `sale_line` (
  `price` decimal(38,2) DEFAULT NULL,
  `qty` int NOT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `lot_id` bigint DEFAULT NULL,
  `purchase_id` bigint DEFAULT NULL,
  `title` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKb0lyl4pwcjp2leuhpulavbqb` (`lot_id`),
  KEY `FKi1csxuhbrgbw2uvpevjq0wj12` (`purchase_id`),
  CONSTRAINT `FKb0lyl4pwcjp2leuhpulavbqb` FOREIGN KEY (`lot_id`) REFERENCES `lot` (`id`),
  CONSTRAINT `FKi1csxuhbrgbw2uvpevjq0wj12` FOREIGN KEY (`purchase_id`) REFERENCES `don_hang` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE `feedback` (
  `approved` bit(1) NOT NULL,
  `author_id` bigint DEFAULT NULL,
  `cake_id` bigint DEFAULT NULL,
  `id` bigint NOT NULL AUTO_INCREMENT,
  `message` varchar(1000) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKixm8h87ni62y8xms4qbhwrufo` (`author_id`),
  KEY `FK1iv2gm17jcfx3d2en95wr7g2r` (`cake_id`),
  CONSTRAINT `FK1iv2gm17jcfx3d2en95wr7g2r` FOREIGN KEY (`cake_id`) REFERENCES `san_pham` (`id`),
  CONSTRAINT `FKixm8h87ni62y8xms4qbhwrufo` FOREIGN KEY (`author_id`) REFERENCES `khach_hang` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO category(name) SELECT DISTINCT danh_muc FROM san_pham;
