# Taste (Continuously Learned by [CommandCode][cmd])

[cmd]: https://commandcode.ai/

# android-overlay
- Overlay control icons (lock, minimize, maximize, close) must be large enough to be easily touchable, with low opacity for minimal visual obstruction. Confidence: 0.85
- Lock/unlock must always be bidirectional from the overlay itself — when locked, the user must still be able to unlock directly from the overlay without relying solely on the notification. Confidence: 0.85
- Overlay interactions must handle all edge cases thoroughly (locked state, minimized state, drag conflicts, window flag transitions) with production-grade robustness. Confidence: 0.80
- Do not show "OVERLAY LOCKED" banner text or lock status messages — keep the overlay minimal and unobtrusive. Confidence: 0.70
- Lock control should be a single floating icon like Messenger chat head — independently draggable, large touch target, low opacity, and minimal. Confidence: 0.70

