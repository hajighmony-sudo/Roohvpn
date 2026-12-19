//! GHOST MOD — kernel / perf assist: zero-copy levels + queue policy
//!
//! Android without root: userspace lean + optional socket hints.
//! Root / desktop Linux: optional stronger paths (qdisc / splice) when available.

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum ZeroCopyLevel {
    Off,
    UserspaceLean,
    SocketHint,
    KernelAssist,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum QueueMode {
    Off,
    UserspaceCodel,
    KernelQdisc,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum DropPolicy {
    Fifo,
    Fair,
    CodelLike,
}

#[derive(Debug, Clone)]
pub struct QueuePolicy {
    pub fq_codel: QueueMode,
    pub target_ms: u32,
    pub interval_ms: u32,
    pub tcp_nodelay: bool,
    pub udp_batch: bool,
    pub max_backlog_ms: u32,
    pub drop_policy: DropPolicy,
}

impl Default for QueuePolicy {
    fn default() -> Self {
        Self {
            fq_codel: QueueMode::UserspaceCodel,
            target_ms: 5,
            interval_ms: 100,
            tcp_nodelay: true,
            udp_batch: true,
            max_backlog_ms: 50,
            drop_policy: DropPolicy::CodelLike,
        }
    }
}

/// Select zero-copy level from intensity + device capabilities.
pub fn select_zero_copy(
    intensity: u8,
    has_root: bool,
    supports_msg_zerocopy: bool,
) -> ZeroCopyLevel {
    if intensity == 0 {
        return ZeroCopyLevel::Off;
    }
    if has_root && intensity >= 71 {
        return ZeroCopyLevel::KernelAssist;
    }
    if supports_msg_zerocopy && intensity >= 36 {
        return ZeroCopyLevel::SocketHint;
    }
    if intensity >= 20 {
        return ZeroCopyLevel::UserspaceLean;
    }
    ZeroCopyLevel::Off
}

/// Select queue mode from intensity + capabilities.
pub fn select_queue_mode(intensity: u8, has_root: bool, want_fq_codel: bool) -> QueueMode {
    if !want_fq_codel || intensity < 15 {
        return QueueMode::Off;
    }
    if has_root && intensity >= 71 {
        return QueueMode::KernelQdisc;
    }
    QueueMode::UserspaceCodel
}

pub fn queue_policy_for_intensity(intensity: u8, has_root: bool) -> QueuePolicy {
    let mut p = QueuePolicy::default();
    p.fq_codel = select_queue_mode(intensity, has_root, true);
    match intensity {
        0..=35 => {
            p.max_backlog_ms = 30;
            p.drop_policy = DropPolicy::Fair;
            p.udp_batch = false;
        }
        36..=70 => {
            p.max_backlog_ms = 50;
            p.drop_policy = DropPolicy::CodelLike;
            p.udp_batch = true;
        }
        _ => {
            p.max_backlog_ms = 40; // tighter under pressure
            p.drop_policy = DropPolicy::CodelLike;
            p.udp_batch = true;
            p.target_ms = 5;
        }
    }
    p
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum KernelAssistLevel {
    None,
    UserspaceAggressive,
    NetfilterMark,
    EbpfLight,
    ZeroCopyAndQueue,
}

pub fn select_assist(intensity: u8, has_root_capabilities: bool) -> KernelAssistLevel {
    match (intensity, has_root_capabilities) {
        (0..=15, _) => KernelAssistLevel::None,
        (16..=35, false) => KernelAssistLevel::UserspaceAggressive,
        (16..=35, true) => KernelAssistLevel::NetfilterMark,
        (36..=70, false) => KernelAssistLevel::UserspaceAggressive,
        (36..=70, true) => KernelAssistLevel::ZeroCopyAndQueue,
        (_, false) => KernelAssistLevel::UserspaceAggressive,
        (_, true) => KernelAssistLevel::ZeroCopyAndQueue,
    }
}

#[derive(Debug, Clone, Default)]
pub struct PacketFlags {
    pub fragment_tls_hello: bool,
    pub fake_ttl: bool,
    pub desync: bool,
    pub random_padding: bool,
    pub out_of_order: bool,
    pub junk_packets: bool,
}

impl PacketFlags {
    pub fn from_intensity(intensity: u8) -> Self {
        let mut f = PacketFlags::default();
        match intensity {
            0..=35 => {
                f.fragment_tls_hello = true;
            }
            36..=70 => {
                f.fragment_tls_hello = true;
                f.fake_ttl = true;
                f.random_padding = true;
            }
            _ => {
                f.fragment_tls_hello = true;
                f.fake_ttl = true;
                f.desync = true;
                f.random_padding = true;
                f.out_of_order = true;
                f.junk_packets = true;
            }
        }
        f
    }
}
