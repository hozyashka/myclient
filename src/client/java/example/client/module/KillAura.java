    /** Поворачивает голову и тело модели игрока, не трогая камеру. */
    private void applyVisual(LocalPlayer p, float yaw) {
        if (!visualInit) {
            renderYaw = p.yHeadRot;
            visualInit = true;
        }
        float next = renderYaw + Mth.wrapDegrees(yaw - renderYaw);
        p.yHeadRotO = renderYaw;
        p.yBodyRotO = renderYaw;
        p.yHeadRot = next;
        p.yBodyRot = next;
        renderYaw = next;
    }

    private void stopRotating(Minecraft mc) {
        if (!rotating) return;
        rotating = false;
        visualInit = false;
        if (mc.player != null) {
            sendRotation(mc, mc.player.getYRot(), mc.player.getXRot());
            mc.player.yHeadRot = mc.player.getYRot();
        }
    }

    private static void sendRotation(Minecraft mc, float yaw, float pitch) {
        if (mc.getConnection() == null || mc.player == null) return;
        mc.getConnection().send(new ServerboundMovePlayerPacket.Rot(
            yaw, pitch, mc.player.onGround(), mc.player.horizontalCollision));
    }
}
