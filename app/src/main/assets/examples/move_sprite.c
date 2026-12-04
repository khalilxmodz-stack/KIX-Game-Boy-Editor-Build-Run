#include <gb/gb.h>

const unsigned char player_tile[] = {
    0x3C,0x3C,0x7E,0x42,0xFF,0x81,0x7E,0x42,
    0x7E,0x42,0x3C,0x24,0x24,0x24,0x66,0x66
};

void main(void)
{
    UINT8 x = 80, y = 72, keys;
    set_sprite_data(0, 1, player_tile);
    set_sprite_tile(0, 0);
    move_sprite(0, x, y);
    DISPLAY_ON;
    SHOW_SPRITES;

    while (1)
    {
        keys = joypad();
        if ((keys & J_LEFT) && x > 8) x--;
        if ((keys & J_RIGHT) && x < 160) x++;
        if ((keys & J_UP) && y > 16) y--;
        if ((keys & J_DOWN) && y < 152) y++;
        move_sprite(0, x, y);
        wait_vbl_done();
    }
}
