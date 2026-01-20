# iptables 基本使用手册

本手册面向日常运维与开发场景，介绍 iptables 的基本概念与常用操作。示例以
Linux 发行版默认的 iptables 命令为准（现代发行版多为 iptables-nft 兼容层）。

## 1. 基本概念

### 1.1 表（table）
iptables 按用途分表，常见表如下：

- **filter**：默认表，用于包过滤（允许/拒绝）。
- **nat**：地址转换（DNAT/SNAT/MASQUERADE）。
- **mangle**：修改报文（标记、TOS 等）。
- **raw**：绕过连接跟踪（高级场景）。
- **security**：SELinux 相关（一般不常用）。

### 1.2 链（chain）
常见内置链：

- **INPUT**：进入本机的流量。
- **OUTPUT**：从本机发出的流量。
- **FORWARD**：经由本机转发的流量。
- **PREROUTING**：路由前（常用于 DNAT）。
- **POSTROUTING**：路由后（常用于 SNAT/MASQUERADE）。

### 1.3 规则与动作（target）
规则由“匹配条件 + 动作”组成，常见动作：

- **ACCEPT**：放行
- **DROP**：丢弃（对端无响应）
- **REJECT**：拒绝（对端收到拒绝）
- **LOG**：记录日志（一般与后续规则配合）

### 1.4 规则顺序
iptables 按**顺序**匹配规则，命中即执行动作并停止继续匹配。  
因此 **规则顺序很重要**。

## 2. 常用查看命令

```bash
# 查看所有规则（带计数、行号）
iptables -L -n -v --line-numbers

# 查看某个表（如 nat）
iptables -t nat -L -n -v --line-numbers

# 以规则形式输出（便于恢复/比对）
iptables -S
```

## 3. 基本操作

```bash
# 追加规则（Append）
iptables -A INPUT -p tcp --dport 22 -j ACCEPT

# 插入规则（Insert），插到第 1 条
iptables -I INPUT 1 -p tcp --dport 22 -j ACCEPT

# 删除规则（按行号）
iptables -D INPUT 3

# 删除规则（按完整规则匹配）
iptables -D INPUT -p tcp --dport 22 -j ACCEPT

# 清空规则（仅清空，不改默认策略）
iptables -F

# 删除自定义链
iptables -X

# 设置默认策略（谨慎）
iptables -P INPUT DROP
iptables -P FORWARD DROP
iptables -P OUTPUT ACCEPT
```

## 4. 连接跟踪（conntrack）
连接跟踪是防火墙常用的状态机制：

```bash
iptables -A INPUT -m conntrack --ctstate ESTABLISHED,RELATED -j ACCEPT
```

常见状态：
- **NEW**：新连接
- **ESTABLISHED**：已建立连接
- **RELATED**：相关连接（如 FTP 数据通道）
- **INVALID**：无效连接（建议丢弃）

## 5. 常用场景示例

### 5.1 最小可用入站策略
示例：允许回环、已建立连接、SSH、HTTP/HTTPS，其余拒绝。

```bash
# 清空并设置默认策略
iptables -F
iptables -P INPUT DROP
iptables -P FORWARD DROP
iptables -P OUTPUT ACCEPT

# 允许回环
iptables -A INPUT -i lo -j ACCEPT

# 允许已建立连接
iptables -A INPUT -m conntrack --ctstate ESTABLISHED,RELATED -j ACCEPT

# 允许 SSH
iptables -A INPUT -p tcp --dport 22 -j ACCEPT

# 允许 HTTP/HTTPS
iptables -A INPUT -p tcp --dport 80 -j ACCEPT
iptables -A INPUT -p tcp --dport 443 -j ACCEPT
```

### 5.2 仅允许特定 IP 访问端口

```bash
# 仅允许 203.0.113.10 访问 8080
iptables -A INPUT -p tcp -s 203.0.113.10 --dport 8080 -j ACCEPT
iptables -A INPUT -p tcp --dport 8080 -j DROP
```

### 5.3 禁止无效连接

```bash
iptables -A INPUT -m conntrack --ctstate INVALID -j DROP
```

### 5.4 简单日志记录

```bash
# 记录被拒绝的流量（注意控制日志量）
iptables -A INPUT -j LOG --log-prefix "iptables drop: " --log-level 4
iptables -A INPUT -j DROP
```

### 5.5 NAT 出口（共享上网）
假设内网为 `192.168.1.0/24`，出口网卡为 `eth0`。

```bash
# 启用 IP 转发
sysctl -w net.ipv4.ip_forward=1

# SNAT/MASQUERADE
iptables -t nat -A POSTROUTING -s 192.168.1.0/24 -o eth0 -j MASQUERADE

# 放行转发
iptables -A FORWARD -s 192.168.1.0/24 -o eth0 -j ACCEPT
iptables -A FORWARD -d 192.168.1.0/24 -m conntrack --ctstate ESTABLISHED,RELATED -j ACCEPT
```

### 5.6 端口转发（DNAT）
将公网 `203.0.113.5:2222` 转发到内网 `192.168.1.10:22`。

```bash
iptables -t nat -A PREROUTING -p tcp -d 203.0.113.5 --dport 2222 \
  -j DNAT --to-destination 192.168.1.10:22

iptables -A FORWARD -p tcp -d 192.168.1.10 --dport 22 -j ACCEPT
```

## 6. 规则持久化
iptables 规则默认在重启后丢失，可用以下方式持久化：

```bash
# 保存规则
iptables-save > /etc/iptables/rules.v4

# 恢复规则
iptables-restore < /etc/iptables/rules.v4
```

不同发行版的持久化方式不同：
- **Debian/Ubuntu**：可使用 `iptables-persistent` 或 `netfilter-persistent`
- **CentOS/RHEL**：使用 `iptables-services`

## 7. 常见注意事项

1. **先放行 SSH 再设置默认 DROP**，避免锁死远程连接。
2. 规则**按顺序匹配**，越精确的规则通常放在前面。
3. IPv6 使用 `ip6tables`，规则与 iptables 类似。
4. 现代发行版可能默认使用 nftables，但 iptables 兼容层依然可用。

---

如需进一步优化（性能、限速、分组管理），建议结合 `ipset` 与 `nftables`。
