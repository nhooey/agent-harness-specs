use serde::Serialize;

pub const MAX_PAYLOAD_SIZE: usize = 128 * 1024;

macro_rules! hook_events {
    ($(
        $(#[$vmeta:meta])*
        $variant:ident {
            display: $display:literal,
            aliases: [$first_alias:literal $(, $alias:literal)* $(,)?],
            traits: ($gate:ident, $matcher:ident, $hub:literal $(,)?),
        }
    ),* $(,)?) => {
        #[derive(Debug, Clone, Copy, PartialEq, Eq, PartialOrd, Ord, Hash, Serialize)]
        #[serde(rename_all = "snake_case")]
