//! Kernel-assisted / low-level helpers for GHOST MOD

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum KernelAssistLevel {
    None,
    UserspaceAggressive,
    NetfilterMark,
    EbpfLight,
}

pub fn select_assist(intensity: u8, has_root_capabilities: bool) -> KernelAssistLevel {
    let level = match intensity {
        0..=35 => "low",
        36..=70 => "medium",
        _ => "high",
    };
    match (level, has_root_capabilities) {
        ("high", true) => KernelAssistLevel::EbpfLight,
        ("high", false) => KernelAssistLevel::UserspaceAggressive,
        ("medium", true) => KernelAssistLevel::NetfilterMark,
        ("medium", false) => KernelAssistLevel::UserspaceAggressive,
        _ => KernelAssistLevel::None,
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
            0..=35 => { f.fragment_tls_hello = true; }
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
