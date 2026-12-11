package com.hbm.machine.reactor.zirnox;
import com.hbm.fluid.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
/** The container keeps the original inventory indices for saved reactors. */
public final class ZirnoxMenu extends AbstractContainerMenu {
    private final Container machine;private final BlockPos position;
    public ZirnoxMenu(int id,Inventory player,RegistryFriendlyByteBuf buffer){this(id,player,buffer.readBlockPos());}
    private ZirnoxMenu(int id,Inventory player,BlockPos pos){this(id,player,player.player.level().getBlockEntity(pos) instanceof ZirnoxBlockEntity reactor?reactor:new SimpleContainer(28),pos);}
    public ZirnoxMenu(int id,Inventory player,Container machine,BlockPos pos){super(ZirnoxContent.MENU.get(),id);this.machine=machine;position=pos;machine.startOpen(player.player);
        int slot = 0;
        for (int row = 0; row < 7; row++) {
            int count = row % 2 == 0 ? 3 : 4;
            int start = count == 3 ? 28 : 10;
            for (int col = 0; col < count; col++) addSlot(new Slot(machine,slot++,start+36*col,10+18*row));
        }
        addSlot(new Slot(machine,24,154,122));
        addSlot(output(machine,26,172,122));
        for(int row=0;row<3;row++)for(int col=0;col<9;col++)addSlot(new Slot(player,9+row*9+col,35+col*18,169+row*18));
        for(int col=0;col<9;col++)addSlot(new Slot(player,col,35+col*18,227));
    }
    private static Slot output(Container machine,int index,int x,int y){return new Slot(machine,index,x,y){@Override public boolean mayPlace(ItemStack stack){return false;}};}
    public BlockPos position(){return position;}public void control(boolean toggle,boolean vent){if(machine instanceof ZirnoxBlockEntity reactor)reactor.control(toggle,vent);}
    @Override public boolean stillValid(Player player){return machine.stillValid(player);}@Override public void removed(Player player){super.removed(player);machine.stopOpen(player);}
    @Override public ItemStack quickMoveStack(Player player,int index){if(index<0||index>=slots.size())return ItemStack.EMPTY;var slot=getSlot(index);if(!slot.hasItem())return ItemStack.EMPTY;var stack=slot.getItem();var copy=stack.copy();if(index<26){if(!moveItemStackTo(stack,26,slots.size(),true))return ItemStack.EMPTY;}else if(FluidContainerRegistry.getFluidContent(stack,HbmFluids.CARBONDIOXIDE)>0){if(!moveItemStackTo(stack,24,25,false))return ItemStack.EMPTY;}else if(!(stack.getItem() instanceof ZirnoxRod)||!moveItemStackTo(stack,0,24,true))return ItemStack.EMPTY;if(stack.getCount()==copy.getCount())return ItemStack.EMPTY;if(stack.isEmpty())slot.setByPlayer(ItemStack.EMPTY);else slot.setChanged();slot.onTake(player,stack);return copy;}
}
