#include <gb/gb.h>

const unsigned char frames[] = {
    0x3C,0x3C,0x7E,0x42,0xFF,0x81,0x7E,0x42,
    0x3C,0x3C,0x7E,0x42,0xDB,0xA5,0x7E,0x42
};

void main(void)
{
    UINT8 frame = 0, tick = 0;
    set_sprite_data(0, 2, frames);
    set_sprite_tile(0, 0);
    move_sprite(0, 80, 72);
    DISPLAY_ON;
    SHOW_SPRITES;

    while (1)
    {
        tick++;
        if (tick == 12)
        {
            tick = 0;
            frame = !frame;
            set_sprite_tile(0, frame);
        }
        wait_vbl_done();
    }
}
