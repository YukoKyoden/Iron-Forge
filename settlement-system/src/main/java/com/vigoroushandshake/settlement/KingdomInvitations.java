package com.vigoroushandshake.settlement;
import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Invitations require the recipient's consent. Expire after ten minutes. */
public final class KingdomInvitations {
    private KingdomInvitations() {}
    private record Invite(UUID kingdom,UUID inviter,long expires) {}
    private static final Map<UUID,Invite> INVITES=new HashMap<>();
    public static boolean invite(ServerPlayer sender,ServerPlayer target,SettlementData.Settlement s) {
        SettlementData data=SettlementData.get(sender.server);
        long now=sender.server.overworld().getGameTime();
        INVITES.entrySet().removeIf(e->e.getValue().expires<now);
        if(!data.canManage(s,sender.getUUID())||data.primaryForPlayer(target.getUUID())!=null
                ||s.memberCount()>=s.tier().memberLimit||INVITES.containsKey(target.getUUID())) return false;
        INVITES.put(target.getUUID(),new Invite(s.id,sender.getUUID(),now+12000));
        target.sendSystemMessage(Component.literal("Invitation to "+s.name+". /settlement accept or /settlement decline (10 minutes)."));
        return true;
    }
    public static int accept(ServerPlayer p) {
        Invite invite=INVITES.remove(p.getUUID());
        SettlementData data=SettlementData.get(p.server);
        SettlementData.Settlement s=invite==null?null:data.get(invite.kingdom);
        if(invite==null||invite.expires<p.server.overworld().getGameTime()||!data.canManage(s,invite.inviter)||!data.addMember(s,p.getUUID())) {
            p.sendSystemMessage(Component.literal("No valid invitation, or the kingdom is full.")); return 0;
        }
        SettlementEvents.syncPlayerMilestones(p,s);
        SettlementNetworking.sendTownCenterToMembers(p.server,s);
        p.sendSystemMessage(Component.literal("You joined "+s.name+" as a recruit. Check /settlement citizenship or the Town Center Project tab."));
        return 1;
    }
    public static int decline(ServerPlayer p) {
        INVITES.remove(p.getUUID()); p.sendSystemMessage(Component.literal("Kingdom invitation declined.")); return 1;
    }
}
