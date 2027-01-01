package industries.angelic.behavioral.entity;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

import net.minecraft.block.BlockDispenser;
import net.minecraft.block.BlockLiquid;
import net.minecraft.dispenser.BehaviorDefaultDispenseItem;
import net.minecraft.dispenser.IBlockSource;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityMobSpawner;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.IIcon;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** New ports share liquid/dispenser/permissions handling without consuming global egg IDs. */
public class ItemMobSpawnEgg extends Item {

    private static final Map<String, ItemMobSpawnEgg> EGGS = new HashMap<>();

    /** Index the actual items after all mods have registered, including eggs with custom item names and icons. */
    public static void indexRegisteredEggs() {
        EGGS.clear();
        for (Object item : Item.itemRegistry) {
            if (item instanceof ItemMobSpawnEgg) {
                ItemMobSpawnEgg egg = (ItemMobSpawnEgg) item;
                EGGS.put(egg.entityName, egg);
            }
        }
    }

    /** Forge's default pick only knows global numeric egg IDs. Use the same name we write to spawners. */
    public static ItemStack pick(Entity entity) {
        if (!(entity instanceof EntityLiving)) return null;
        ItemMobSpawnEgg egg = EGGS.get(EntityList.getEntityString(entity));
        return egg != null && egg.available.getAsBoolean() ? new ItemStack(egg) : null;
    }

    protected final String entityName;
    private final Function<World, ? extends EntityLiving> factory;
    private final int primary, secondary;
    private final java.util.function.BooleanSupplier available;

    public ItemMobSpawnEgg(String modid, String name, int primary, int secondary,
        Function<World, ? extends EntityLiving> factory, java.util.function.BooleanSupplier available) {
        this.entityName = modid + "." + name;
        this.primary = primary;
        this.secondary = secondary;
        this.factory = factory;
        this.available = available;
        setUnlocalizedName("spawn_egg_" + name);
        setCreativeTab(net.minecraft.creativetab.CreativeTabs.tabMisc);
    }

    @Override
    public boolean requiresMultipleRenderPasses() {
        return true;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerIcons(net.minecraft.client.renderer.texture.IIconRegister icons) {}

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIconFromDamageForRenderPass(int damage, int pass) {
        return Items.spawn_egg.getIconFromDamageForRenderPass(damage, pass);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int getColorFromItemStack(ItemStack stack, int pass) {
        return pass == 0 ? primary : secondary;
    }

    @Override
    public boolean onItemUse(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side, float hx,
        float hy, float hz) {
        if (!available.getAsBoolean()) return false;
        if (!world.canMineBlock(player, x, y, z) || !player.canPlayerEdit(x, y, z, side, stack)) return false;
        if (world.getBlock(x, y, z) == Blocks.mob_spawner) {
            if (!world.isRemote) {
                if (!(world.getTileEntity(x, y, z) instanceof TileEntityMobSpawner)) return false;
                TileEntityMobSpawner tile = (TileEntityMobSpawner) world.getTileEntity(x, y, z);
                tile.func_145881_a()
                    .setEntityName(entityName);
                tile.markDirty();
                world.markBlockForUpdate(x, y, z);
                if (!player.capabilities.isCreativeMode) --stack.stackSize;
            }
            return true;
        }
        EnumFacing facing = EnumFacing.getFront(side);
        int sx = x + facing.getFrontOffsetX(), sy = y + facing.getFrontOffsetY(), sz = z + facing.getFrontOffsetZ();
        if (!player.canPlayerEdit(sx, sy, sz, side, stack)) return false;
        if (!world.isRemote && spawn(world, stack, sx + .5, sy, sz + .5) && !player.capabilities.isCreativeMode)
            --stack.stackSize;
        return true;
    }

    @Override
    public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
        if (world.isRemote) return stack;
        MovingObjectPosition hit = getMovingObjectPositionFromPlayer(world, player, true);
        if (hit != null && hit.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK
            && world.getBlock(hit.blockX, hit.blockY, hit.blockZ) instanceof BlockLiquid
            && world.canMineBlock(player, hit.blockX, hit.blockY, hit.blockZ)
            && player.canPlayerEdit(hit.blockX, hit.blockY, hit.blockZ, hit.sideHit, stack)
            && spawn(world, stack, hit.blockX + .5, hit.blockY, hit.blockZ + .5)
            && !player.capabilities.isCreativeMode) --stack.stackSize;
        return stack;
    }

    /** Species-specific initialization after the vanilla spawn callback. */
    protected void onSpawn(EntityLiving entity) {}

    public boolean spawn(World world, ItemStack stack, double x, double y, double z) {
        if (world.isRemote || !available.getAsBoolean()) return false;
        EntityLiving entity = factory.apply(world);
        boolean clear = false;
        // Swept collision, not a clear center block: broad sharks must not start inside a shore wall.
        for (int up = 0; up <= 4; up++) {
            entity.setLocationAndAngles(x, y + up, z, world.rand.nextFloat() * 360, 0);
            if (world.getCollidingBoundingBoxes(entity, entity.boundingBox)
                .isEmpty()) {
                clear = true;
                break;
            }
        }
        if (!clear) return false;
        entity.onSpawnWithEgg(null);
        onSpawn(entity);
        entity.rotationYawHead = entity.renderYawOffset = entity.rotationYaw;
        if (stack.hasDisplayName()) entity.setCustomNameTag(stack.getDisplayName());
        return world.spawnEntityInWorld(entity);
    }

    public void registerDispenserBehavior() {
        BlockDispenser.dispenseBehaviorRegistry.putObject(this, new BehaviorDefaultDispenseItem() {

            @Override
            protected ItemStack dispenseStack(IBlockSource source, ItemStack stack) {
                EnumFacing face = BlockDispenser.func_149937_b(source.getBlockMetadata());
                if (spawn(
                    source.getWorld(),
                    stack,
                    source.getX() + face.getFrontOffsetX() * 1.125,
                    source.getY() + face.getFrontOffsetY() * 1.125,
                    source.getZ() + face.getFrontOffsetZ() * 1.125)) --stack.stackSize;
                return stack;
            }
        });
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void getSubItems(Item item, net.minecraft.creativetab.CreativeTabs tab, java.util.List items) {
        if (available.getAsBoolean()) super.getSubItems(item, tab, items);
    }
}
