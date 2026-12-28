package rctest;
import static rctest.T.*; import static rctest.Stride.*;
import com.chromeware.cyberware.*; import kr.retrochrome.*; import kr.retrochrome.strider.*; import kr.retrochrome.tail.Tail;
import net.minecraft.core.*; import net.minecraft.core.registries.*; import net.minecraft.resources.*; import net.minecraft.world.entity.*; import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.item.*; import net.minecraft.world.level.block.*; import net.minecraft.world.phys.*; import net.neoforged.neoforge.common.NeoForge;
class Tails {
  static LivingEntity z; static float h; static long last; static int heavy; static String[] shots; static int si;
  static Tail.Strike st(net.minecraft.world.entity.player.Player p){ return p.hasData(Tail.STRIKE)?p.getData(Tail.STRIKE):Tail.Strike.NONE; }
  static void spawn(EntityType<? extends Mob> t,double x,double zz){ srv(2,p->{ if(z!=null) z.discard(); z=mob(p,t,x,Y,zz,false); if(t!=EntityType.VILLAGER){ z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100); } z.setHealth(100); h=z.getHealth(); last=st(p).time(); }); step(6,()->{}); }
  /** 클릭하고 꼬리가 닿는 순간 찍기 */
  static void hit(String shot,double... c){ click(); for(int i=0;i<16;i++) step(0,()->{ var s=st(mc().player); long d=mc().level.getGameTime()-s.time(); if(shot!=null&&s.time()>0&&d>=(s.heavy()?6:4)&&d<=(s.heavy()?7:5)){ want=shot; cam=c.length==0?null:c; } }); }
  static void plan(){
    NeoForge.EVENT_BUS.addListener(Stride::pre); NeoForge.EVENT_BUS.addListener(Stride::post);
    step(20,()->mc().setScreen(null));
    srv(40,p->{ var l=p.serverLevel(); l.setDayTime(3000); for(int x=-6;x<=6;x++) for(int k=-10;k<=60;k++) l.setBlock(new BlockPos(x,Y-1,k),((x+k)&1)==0?Blocks.SMOOTH_STONE.defaultBlockState():Blocks.POLISHED_ANDESITE.defaultBlockState(),2);
      clear(p); put(p,it(Retro.SCORPION_TAIL)); p.teleportTo(l,0.5,Y,0.5,0,0); });
    srv(5,p->{ check("tail installed",Retro.SCORPION_TAIL.active(p)&&Retro.SCORPION_TAIL.active(mc().player),"");
      for(var r:new Retro[]{Retro.SCORPION_TAIL,Retro.MANTID_STRIDERS}){ var o=p.server.getRecipeManager().byKey(RetroChrome.id(r.id)); check("mechanical recipe "+r.id,o.isPresent()&&BuiltInRegistries.RECIPE_TYPE.getKey(o.get().value().getType()).toString().equals("create:mechanical_crafting")&&o.get().value().getResultItem(p.registryAccess()).is(it(r).getItem()),o.map(q->BuiltInRegistries.RECIPE_TYPE.getKey(q.value().getType())+" "+q.value().getIngredients().size())); } });
    side(25,"t_side",90,2.9,0.2,0.9); side(3,"t_front",25,2.9,0.4,0.9); side(3,"t_back",150,2.9,0.4,0.9);
    step(0,()->keys(true,false)); step(12,()->{}); side(1,"t_walk",80,2.9,0.2,0.9); step(0,()->mc().player.setYRot(90)); step(6,()->{}); side(1,"t_turn",170,2.9,1.0,0.9);
    tp(0.5,Y,0.5,0,0); hit(null); step(0,()->check("no strike without a target",st(mc().player).time()==0,st(mc().player)));
    spawn(EntityType.HUSK,0.5,4.3); step(50,()->{}); srv(1,p->check("never strikes by itself",z.getHealth()==h&&st(p).time()==0,z.getHealth()));
    step(2,()->log("reach "+mc().player.entityInteractionRange()+" "+mc().hitResult.getType()+" gap "+Tail.gap(mc().player,z)));
    spawn(EntityType.HUSK,0.5,5.0); step(2,()->log("reach "+mc().player.entityInteractionRange()+" "+mc().hitResult.getType()+" gap "+Tail.gap(mc().player,z))); srv(1,p->last=0);
    hit("s_side",100,4.2,0.8,1.0); srv(1,p->{ check("stab hits beyond reach",h-z.getHealth()>3&&h-z.getHealth()<4.5&&!st(p).heavy(),h-z.getHealth()); h=z.getHealth(); });
    hit("s_first"); srv(1,p->{ check("second stab",h-z.getHealth()>3&&!z.hasEffect(Tail.VENOM),h-z.getHealth()); h=z.getHealth(); });
    hit("s_heavy",80,4.2,0.9,1.0); srv(0,p->{ check("third is a sting with venom on undead",st(p).heavy()&&z.hasEffect(Tail.VENOM)&&h-z.getHealth()>5.5,h-z.getHealth()+" "+z.getEffect(Tail.VENOM)); check("slowed",z.getAttributeValue(Attributes.MOVEMENT_SPEED)<z.getAttributeBaseValue(Attributes.MOVEMENT_SPEED)*.7,z.getAttributeValue(Attributes.MOVEMENT_SPEED)); });
    side(12,"t_venom",120,2.9,0.5,1.0); step(100,()->{}); srv(1,p->{ double d=h-z.getHealth(); check("venom ticks ~10",d>14&&d<18.5&&!z.hasEffect(Tail.VENOM),d); });
    spawn(EntityType.HUSK,0.5,2.6); hit("s_first2"); srv(1,p->check("punch and stab together",h-z.getHealth()>4,h-z.getHealth())); hit(null); hit("s_first3");
    spawn(EntityType.HUSK,1.6,2.4); step(2,()->face(0,70)); step(2,()->check("aiming at a block",mc().hitResult.getType()==HitResult.Type.BLOCK,mc().hitResult.getType())); hit(null); srv(1,p->check("mining does not strike",z.getHealth()==h&&st(p).time()==last,z.getHealth()+"/"+h)); step(1,()->face(0,0));
    spawn(EntityType.VILLAGER,0.5,4.3); hit(null); srv(1,p->check("villager is safe",st(p).time()==last,st(p)));
    spawn(EntityType.COW,2.3,3.2); hit(null); srv(1,p->check("cow beside me is safe",st(p).time()==last,st(p))); spawn(EntityType.COW,0.5,4.6); step(2,()->face(0,12)); hit(null); srv(1,p->check("aimed cow is hit",st(p).time()!=last&&z.getHealth()<h,z.getHealth())); step(1,()->face(0,0));
    spawn(EntityType.HUSK,0.5,8.5); hit(null); srv(1,p->{ check("out of range",st(p).time()==last,st(p)); z.discard(); });
    srv(3,p->p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("sophisticatedbackpacks:gold_backpack"))))); side(8,"t_pack",100,2.9,0.3,0.9); side(2,"t_pack2",150,2.9,0.6,0.9);
    srv(3,p->{ p.setItemSlot(EquipmentSlot.CHEST,ItemStack.EMPTY); put(p,it(Retro.MANTID_STRIDERS)); check("both fit",Retro.MANTID_STRIDERS.active(p)&&Retro.SCORPION_TAIL.active(p),""); }); side(8,"c_stand",40,2.9,0.4,0.9);
    tp(0.5,Y,0.5,0,0); run(32); side(1,"c_side",90,2.4,0.4,0.8); side(2,"c_front",35,2.6,0.7,0.8); side(2,"c_back",150,2.6,0.8,0.8); view(1,"c_first");
    // 덮치기 마무리
    tp(0.5,Y,8.5,0,0); srv(1,p->{ z=mob(p,EntityType.PILLAGER,0.5,Y,41.5,false); z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100); z.setHealth(100); h=100; last=st(p).time(); heavy=0; n0=0; });
    run(20); for(int i=0;i<70;i++) step(0,()->{ var p=mc().player; mc().options.keyJump.setDown(cm()==Strides.Mode.GALLOP&&p.getZ()>29&&n0==0); if(cm()==Strides.Mode.LEAP&&n0==0){ n0=1; net.minecraft.client.KeyMapping.click(mc().options.keyAttack.getKey()); } var s=st(p); if(s.time()!=last&&s.heavy()){ long d=mc().level.getGameTime()-s.time(); heavy=1; if(d==3){want="c_wind";cam=new double[]{70,2.9,0.6,0.9};} if(d==7){want="c_finish";cam=new double[]{70,2.9,0.6,0.9};} } });
    step(0,()->keys(false,false)); srv(2,p->{ check("pounce ends with a sting",heavy==1&&z.hasEffect(Tail.VENOM)&&100-z.getHealth()>24,100-z.getHealth()); z.discard(); });
    // 총을 들었을 때
    srv(2,p->{ clear(p); put(p,it(Retro.SCORPION_TAIL)); put(p,it(Retro.MANTID_STRIDERS)); p.getInventory().clearContent(); var g=com.tacz.guns.api.item.builder.GunItemBuilder.create().setId(ResourceLocation.parse("tacz:ak47")).setAmmoCount(30).setFireMode(com.tacz.guns.api.item.gun.FireMode.SEMI).build(); p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,g); });
    tp(0.5,Y,0.5,0,0); spawn(EntityType.HUSK,0.5,5.0); step(20,()->log("gun "+mc().player.getMainHandItem()+" "+com.chromeware.compat.guns.GunCyberware.holdingGun(mc().player))); hit("gun_first"); srv(1,p->check("tail helps while holding a gun",st(p).time()!=last&&h-z.getHealth()>3,h-z.getHealth()+" "+st(p)));
    spawn(EntityType.HUSK,0.5,9.5); hit(null); srv(1,p->{ check("no tail at gun range",st(p).time()==last,st(p)); z.discard(); });
    run(34); step(0,()->check("gallop with a gun",cm()==Strides.Mode.GALLOP,cm())); side(1,"gun_run",80,2.4,0.4,0.7); step(3,()->mc().options.keyUse.setDown(true)); step(2,()->check("aiming stands up",cm()==Strides.Mode.NONE,cm())); view(4,"gun_aim"); step(1,()->{mc().options.keyUse.setDown(false);keys(false,false);});
    // 움직이는 모습
    step(1,()->Paint.smiley()); srv(1,p->{ p.getInventory().clearContent(); p.setData(PlayerData.IMPLANT_COLORS,Paint.arms()); });
    for(int q=0;q<2;q++) srv(2,p->{ com.chromeware.body.CyberLimbs.install(p,com.chromeware.body.BodyPart.LEFT_ARM); com.chromeware.body.CyberLimbs.install(p,com.chromeware.body.BodyPart.RIGHT_ARM); });
    srv(1,p->clear(p)); srv(1,p->put(p,it(Retro.SCORPION_TAIL))); srv(1,p->put(p,it(Retro.MANTID_STRIDERS))); tp(0.5,Y,0.5,0,0); spawn(EntityType.HUSK,0.5,3.6);
    for(int i=0;i<58;i++){ int k=i; step(0,()->{ if(k==6||k==22||k==38) net.minecraft.client.KeyMapping.click(mc().options.keyAttack.getKey()); want="clip%03d".formatted(k); cam=new double[]{62,4.0,0.8,1.0}; }); }
    srv(1,p->z.discard()); step(0,()->keys(true,true)); for(int i=58;i<120;i++) side(0,"clip%03d".formatted(i),115,3.0,0.5,0.8); step(1,()->keys(false,false));
    srv(3,p->p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE))); srv(1,p->p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.IRON_LEGGINGS))); side(8,"t_armor",130,2.9,0.4,0.9);
    step(5,()->Jei.show(it(Retro.SCORPION_TAIL))); step(8,()->shot("jei_tail")); step(4,()->Jei.show(it(Retro.MANTID_STRIDERS))); step(8,()->shot("jei_legs")); step(4,()->mc().setScreen(null));
    srv(5,p->clear(p)); side(8,"t_none",120,2.9,0.4,0.9); step(5,()->{});
  }
}
