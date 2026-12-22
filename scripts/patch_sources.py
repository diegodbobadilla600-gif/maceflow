from pathlib import Path

screen_path = Path("src/client/java/com/maceflow/client/MaceFlowScreen.java")
source = screen_path.read_text(encoding="utf-8")

needle = """    private void applyKey(int target, InputConstants.Key key) {
        MaceFlowConfig cfg = MaceFlowConfig.get();
"""
replacement = """    private void applyKey(int target, InputConstants.Key key) {
        // SDL keyboard-state reads require a valid SDL scancode (1..511).
        // Reject unknown, mouse, negative, and one-past-the-end values before KeyMapping.setKey().
        if (!MaceFlowConfig.isValidScancode(key)) {
            Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(
                    net.minecraft.network.chat.Component.literal(
                            "[MaceFlow] Tecla inválida para SDL. Escolha uma tecla do teclado."
                    )
            );
            return;
        }

        MaceFlowConfig cfg = MaceFlowConfig.get();
"""
if needle not in source:
    raise SystemExit("Could not locate MaceFlowScreen.applyKey; refusing to produce an unsafe build.")

source = source.replace(needle, replacement, 1)
screen_path.write_text(source, encoding="utf-8")
print("Applied SDL scancode validation to the ClickGUI key remapper.")
