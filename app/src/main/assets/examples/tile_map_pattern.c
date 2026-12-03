#include <gb/gb.h>

const unsigned char tile_data[] = {
    0xAA,0x55,0x55,0xAA,0xAA,0x55,0x55,0xAA,
    0x55,0xAA,0xAA,0x55,0x55,0xAA,0xAA,0x55
};
const unsigned char map_data[] = {
    0,0,0,0,0,0,0,0,
    0,0,0,0,0,0,0,0
};

void main(void)
{
    set_bkg_data(0, 1, tile_data);
    set_bkg_tiles(0, 0, 8, 2, map_data);
    DISPLAY_ON;
    SHOW_BKG;
    while (1) wait_vbl_done();
}
