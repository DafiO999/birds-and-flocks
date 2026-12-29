// Native-resolution bird skins and spawn-egg resources; no external art.
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { png } from './native-png.mjs';

const resources=path.resolve(path.dirname(fileURLToPath(import.meta.url)),'../src/main/resources');
const species=[
  {id:'grove_finch',name:'Grove Finch',body:0xE4B449,light:0xF3D782,shade:0xB48335,wing:0x8E713D,tip:0x665033,head:0xEBC15D,tail:0xB88D3D,belly:0xF3E3B6,beak:0xD88654,feet:0xA77A43},
  {id:'azure_swift',name:'Azure Swift',body:0x2C819F,light:0x65B2C0,shade:0x1E5577,wing:0x215C7C,tip:0x173E59,head:0x3893AE,tail:0x20536E,belly:0xD6E9DE,beak:0x293E4C,feet:0x344A56},
  {id:'dusk_owl',name:'Dusk Owl',body:0x806D93,light:0xAD98BD,shade:0x594A6A,wing:0x695675,tip:0x4F425E,head:0x8F7AA2,tail:0x705A82,belly:0xE8D9B8,beak:0xBC8B4E,feet:0xA77E4A},
  {id:'verdant_parakeet',name:'Verdant Parakeet',body:0x39934C,light:0x89CD64,shade:0x246B3D,wing:0x2D7845,tip:0x165B3A,head:0x4AAA56,tail:0x26764A,belly:0xD1DC73,beak:0xD9B15A,feet:0x837A68},
  {id:'cloud_dove',name:'Cloud Dove',body:0xF2F1E9,light:0xFFFFFF,shade:0xC2CAD3,wing:0xDEE3E8,tip:0xA6B4C3,head:0xFAF7F0,tail:0xD8E0E7,belly:0xFFF7E5,beak:0x8D8790,feet:0xCE9996},
  {id:'sable_raven',name:'Sable Raven',body:0x252A35,light:0x566278,shade:0x131822,wing:0x202735,tip:0x3E4C64,head:0x3A404E,tail:0x1D2531,belly:0x343B49,beak:0x626873,feet:0x393D47},
  {id:'marsh_heron',name:'Marsh Heron',body:0x6F8496,light:0xA9BBC8,shade:0x4C5D6E,wing:0x5E7285,tip:0x2F3A48,head:0xEDEFF0,tail:0x566878,belly:0xE9EEF0,beak:0xE0B33C,feet:0xB9A04A},
  {id:'dune_hoopoe',name:'Dune Hoopoe',body:0xD9925A,light:0xF0B983,shade:0xA9643A,wing:0x2B2622,tip:0x2B2622,head:0xE09A5E,tail:0x2B2622,belly:0xEBC49A,beak:0x4A3B33,feet:0x6E6259},
  {id:'frost_puffin',name:'Frost Puffin',body:0x23272E,light:0x4A5362,shade:0x12151A,wing:0x1E2229,tip:0x15181D,head:0x23272E,tail:0x1A1D23,belly:0xF4F3EE,beak:0xE8662E,feet:0xF08A2C},
  {id:'river_mallard',name:'River Mallard',body:0x9EA3A3,light:0xC9CDCB,shade:0x6F7577,wing:0x857B6E,tip:0x5A5248,head:0x1F6B45,tail:0x2C2B2A,belly:0x7A4632,beak:0xE1C14A,feet:0xEB8A2C},
  {id:'glacier_penguin',name:'Glacier Penguin',body:0x1E232B,light:0x3A4350,shade:0x12161C,wing:0x1E232B,tip:0x151920,head:0x15181E,tail:0x15181E,belly:0xF5F4EE,beak:0x2A2A2E,feet:0x2A2A2E},
  {id:'shore_gull',name:'Shore Gull',body:0xF4F5F2,light:0xFFFFFF,shade:0xCDD3D8,wing:0xA9B4BE,tip:0x24272B,head:0xF7F7F4,tail:0xF1F2EF,belly:0xFAFAF7,beak:0xEFC43F,feet:0xE3A27A},
];
const rgba=color=>[color>>16&255,color>>8&255,color&255,255];
const mix=(a,b,t)=>((Math.round((a>>16&255)*(1-t)+(b>>16&255)*t)<<16)
  |(Math.round((a>>8&255)*(1-t)+(b>>8&255)*t)<<8)|Math.round((a&255)*(1-t)+(b&255)*t));
function skin(s) {
  const pixels=Array.from({length:64},()=>Array(64).fill(s.body));
  const fill=(x,y,w,h,color)=>{for(let row=y;row<y+h;row++)for(let col=x;col<x+w;col++)pixels[row][col]=color;};
  const feathers=(x,y,w,h,base,shadow,light)=>{
    for(let row=0;row<h;row++)for(let col=0;col<w;col++) {
      let color=base;
      if(row%3===2 && (col+(row/3|0)%2)%4===1)color=shadow;
      else if(row%3===0 && col%4===0)color=mix(base,light,.35);
      pixels[y+row][x+col]=color;
    }
  };
  feathers(0,0,22,12,s.body,s.shade,s.light);
  feathers(0,16,22,12,s.head,mix(s.head,s.shade,.45),s.light);
  feathers(24,0,14,s.id==='sable_raven' || s.id==='marsh_heron' || s.id==='shore_gull'?10:9,s.wing,mix(s.wing,s.tip,.7),s.light);
  feathers(24,10,11,8,s.tip,mix(s.tip,0x202735,.25),s.wing);
  feathers(24,20,15,9,s.tail,s.tip,s.light);
  feathers(40,24,8,8,s.belly,mix(s.belly,s.body,.15),0xFFF2D5);
  fill(36,12,7,5,mix(s.head,s.light,.45));
  fill(48,0,8,8,s.beak);fill(56,0,8,8,s.feet);
  // Vanilla-style eyes are single dark texels on the head, never raised geometry.
  if(s.id==='dusk_owl') {
    const hood=0x665671,brow=0xC8BFB2,cheek=0xE5DAC3,beard=0xC9BEA9;
    // Silvered crown and quiet horizontal brows frame two small, attentive eyes.
    // Keep the facial discs painted on the skin: no rings or raised eyeballs.
    fill(4,16,5,4,hood);
    fill(5,16,3,1,mix(hood,s.light,.4));
    fill(5,19,3,1,mix(hood,brow,.45));
    fill(0,20,18,4,hood);
    const face=['bbhbb','cehec','ccncc','.vvv.'];
    const faceColors={b:brow,h:hood,c:cheek,e:0x202020,n:0xBEAC8B,v:beard};
    for(let y=0;y<4;y++)for(let x=0;x<5;x++) {
      const mark=face[y][x];
      if(mark!=='.')pixels[20+y][4+x]=faceColors[mark];
    }
    // Pale temple feathers wrap into the side UVs; darker nape feathers form a hood.
    for(const x of [2,10]){pixels[20][x]=mix(hood,brow,.55);pixels[21][x]=brow;pixels[22][x]=beard;}
    for(const x of [14,16])pixels[22][x]=mix(hood,s.light,.25);
    // An ordered, softly barred breast reads as mature plumage rather than a blank bib.
    fill(40,24,8,8,cheek);
    for(let y=24;y<32;y++)for(let x=40;x<48;x++) {
      if(y%3===1 && x%2===0)pixels[y][x]=0xA69A8D;
      else if(y%3===2)pixels[y][x]=mix(cheek,beard,.45);
    }
    fill(36,12,7,5,hood);
    fill(37,12,1,1,brow);fill(40,12,1,1,brow);
  } else if(s.id==='sable_raven') {
    // A longer corvid head uses 4x4 side UVs; keep the eyes flat and understated.
    fill(0,20,4,3,s.head);fill(8,20,4,3,s.head);
    pixels[20][1]=mix(s.head,s.light,.4);pixels[20][10]=mix(s.head,s.light,.4);
    pixels[21][1]=0x202020;pixels[21][10]=0x202020;
    for(let y=4;y<9;y+=3)fill(24,y,14,1,mix(s.wing,s.tip,.4));
  } else if(s.id==='marsh_heron') {
    // Narrow 2x3x3 skull: side faces begin at (0,19) and (5,19). A black cap and
    // brow stripe run back into the trailing plume; the neck reuses the pale breast UVs.
    const cap=0x2A3038,white=s.head;
    fill(0,16,10,6,white);fill(3,16,2,3,cap);
    fill(0,19,2,1,cap);fill(6,19,4,1,cap);
    pixels[20][1]=0x202020;pixels[20][6]=0x202020;
    fill(36,12,7,5,cap);
    fill(40,24,8,8,s.belly);
    for(let y=26;y<30;y+=2)pixels[y][42]=s.shade;
    for(let y=4;y<10;y+=3)fill(24,y,14,1,mix(s.wing,s.tip,.55));
  } else {
    if(s.id==='dune_hoopoe') {
      // Bold black-and-white bars on wings and tail; cinnamon crest with black tips.
      const white=0xF3EEE2,black=s.wing;
      for(const y of [1,3,5,7])fill(24,y,14,1,white);
      for(const y of [11,13,15])fill(24,y,11,1,white);
      fill(24,22,15,1,white);fill(24,26,15,1,white);
      fill(36,12,7,5,0xE8A566);fill(36,12,7,2,black);
      for(let x=41;x<47;x+=2)pixels[25][x]=mix(s.belly,s.shade,.35);
    }
    if(s.id==='frost_puffin') {
      // White cheeks under a black cap; slate-based orange bill with a plain red tip.
      fill(0,20,9,2,0xECEBE6);fill(3,22,3,1,0xECEBE6);
      fill(48,0,8,5,s.beak);fill(48,2,1,3,0x5B6B82);fill(52,2,2,3,0x5B6B82);
      fill(50,0,1,2,0xF2C14B);
      fill(48,5,8,3,0xD9482B);
      fill(40,24,8,8,s.belly);
    }
    if(s.id==='verdant_parakeet') {
      fill(0,21,3,1,mix(s.head,s.belly,.45));fill(6,21,3,1,mix(s.head,s.belly,.45));
      fill(48,4,8,4,0x8D6F2F);
    }
    if(s.id==='cloud_dove')fill(24,6,14,1,mix(s.wing,s.tip,.45));
    if(s.id==='river_mallard') {
      // Green head over a thin white collar; blue speculum edged in white; chestnut breast.
      fill(0,21,12,1,0xF1F0EA);
      for(const x of [25,30]){fill(x,6,3,1,0x3D5FB0);fill(x,7,3,1,0xF1F0EA);}
      for(let x=41;x<47;x+=2)pixels[26][x]=mix(s.belly,s.light,.25);
    }
    if(s.id==='glacier_penguin') {
      // Black back and hood, white front plate, a golden ear patch and a warm upper breast.
      const gold=0xF2A93B;
      // The front of the single 5x7x5 body box carries the breast; there is no separate chest plate.
      fill(5,5,5,7,s.belly);fill(10,0,5,5,s.belly);fill(5,5,5,1,0xF7C95A);fill(5,6,5,1,0xFAE6B0);
      // The 4x4x4 head's side faces begin at (0,20) and (8,20); eyes sit one texel from the front edge
      // with the golden ear patch curving behind and below them.
      fill(0,22,3,1,gold);fill(9,22,3,1,gold);fill(0,21,2,1,gold);fill(10,21,2,1,gold);
      pixels[21][2]=0x202020;pixels[21][9]=0x202020;
      fill(51,0,2,3,0xE8833A);
    }
    if(s.id==='shore_gull') {
      // Pale gray mantle, black wingtips with white mirrors and a red spot on the lower bill.
      fill(6,0,4,6,s.wing);
      for(const [x,y] of [[26,12],[30,12],[27,15],[32,15]])pixels[y][x]=0xF4F5F2;
      fill(48,5,8,3,0xD8452E);
    }
    // The two side faces of a 3x3x3 head begin at (0,19) and (6,19).
    if(s.id!=='glacier_penguin'){pixels[20][1]=0x202020;pixels[20][7]=0x202020;}
  }
  return png(64,64,(x,y)=>rgba(pixels[y][x]));
}
function write(file,content) {
  const target=path.join(resources,file);fs.mkdirSync(path.dirname(target),{recursive:true});
  fs.writeFileSync(target,Buffer.isBuffer(content)?content:JSON.stringify(content,null,2)+'\n');
}
// Remove retired item assets and translations so regeneration cannot restore shedding content.
for(const dir of ['textures/item','models/item']) {
  const target=path.join(resources,'assets/birdsandflocks',dir);
  if(fs.existsSync(target))for(const name of fs.readdirSync(target))if(name.includes('_feather.'))fs.unlinkSync(path.join(target,name));
}
const langPath=path.join(resources,'assets/birdsandflocks/lang/en_us.json'),lang=JSON.parse(fs.readFileSync(langPath,'utf8'));
for(const key of Object.keys(lang))if(key.endsWith('_feather'))delete lang[key];
for(const s of species) {
  write(`assets/birdsandflocks/textures/entity/${s.id}.png`,skin(s));
  write(`assets/birdsandflocks/models/item/${s.id}_spawn_egg.json`,{parent:'minecraft:item/template_spawn_egg'});
  write(`data/birdsandflocks/loot_table/entities/${s.id}.json`,{type:'minecraft:entity',pools:[]});
  lang[`entity.birdsandflocks.${s.id}`]=s.name;
  lang[`item.birdsandflocks.${s.id}_spawn_egg`]=`${s.name} Spawn Egg`;
}
const habitats={
  verdant_parakeet:{weight:10,biomes:['#minecraft:is_jungle','minecraft:bamboo_jungle','minecraft:forest'],common:['is_jungle']},
  cloud_dove:{weight:10,biomes:['minecraft:plains','minecraft:sunflower_plains','minecraft:meadow','minecraft:flower_forest','minecraft:cherry_grove'],common:['is_plains','is_floral']},
  sable_raven:{weight:8,biomes:['#minecraft:is_forest','#minecraft:is_taiga','#minecraft:is_hill','minecraft:snowy_slopes','minecraft:frozen_peaks','minecraft:jagged_peaks','minecraft:stony_peaks'],common:['is_forest','is_taiga','is_hill','is_mountain/peak','is_mountain/slope']},
  grove_finch:{weight:12,biomes:['#minecraft:is_forest','minecraft:flower_forest','minecraft:meadow'],common:['is_forest','is_flower_forest']},
  azure_swift:{weight:10,biomes:['minecraft:plains','minecraft:sunflower_plains','minecraft:meadow','#minecraft:is_savanna','#minecraft:is_hill'],common:['is_plains','is_savanna','is_hill']},
  dusk_owl:{weight:8,biomes:['#minecraft:is_forest','#minecraft:is_taiga','minecraft:grove'],common:['is_forest','is_taiga']},
  marsh_heron:{weight:8,biomes:['minecraft:swamp','minecraft:mangrove_swamp'],common:['is_swamp']},
  dune_hoopoe:{weight:8,biomes:['minecraft:desert','#minecraft:is_badlands'],common:['is_desert','is_badlands']},
  frost_puffin:{weight:8,biomes:['minecraft:snowy_plains','minecraft:ice_spikes','minecraft:snowy_beach','minecraft:frozen_ocean'],common:['is_snowy_plains','is_icy','is_aquatic_icy']},
  river_mallard:{weight:12,biomes:['minecraft:river','minecraft:swamp'],common:['is_river']},
  glacier_penguin:{weight:8,biomes:['minecraft:snowy_beach','minecraft:snowy_plains','minecraft:ice_spikes','minecraft:frozen_river','minecraft:frozen_ocean','minecraft:deep_frozen_ocean'],common:['is_icy','is_aquatic_icy','is_snowy_plains']},
  shore_gull:{weight:10,biomes:['minecraft:beach','minecraft:stony_shore','#minecraft:is_ocean'],common:['is_beach','is_stony_shores','is_ocean']},
};
const commonTag=id => ({id:`#c:${id}`,required:false});
write('data/birdsandflocks/tags/block/bird_spawnable_on.json',{
  replace:false,values:['#minecraft:dirt','#minecraft:leaves','minecraft:moss_block','minecraft:snow_block',
    // Wetland, desert/badlands and frozen-coast supports for the heron, hoopoe and puffin.
    'minecraft:mud','#minecraft:sand','#minecraft:terracotta','minecraft:snow','#minecraft:ice',commonTag('sands'),
    // Riverbank and rocky-coast supports for the mallard and gull.
    'minecraft:gravel','minecraft:stone'],
});
// Integration is activated by mod presence, without linking to Witchcraft classes.
const witchcraft={grove_finch:'gilded_grove',azure_swift:'sorblands',dusk_owl:null};
const loaded={type:'neoforge:mod_loaded',modid:'witchcraft'};
for(const [id,habitat] of Object.entries(habitats)) {
  const integrated=Object.hasOwn(witchcraft,id);
  write(`data/birdsandflocks/tags/worldgen/biome/spawns_${id}.json`,{
    replace:false,values:[...habitat.biomes,...habitat.common.map(commonTag)],
  });
  const modifier={type:'neoforge:add_spawns',biomes:`#birdsandflocks:spawns_${id}`,
    spawners:{type:`birdsandflocks:${id}`,weight:habitat.weight,minCount:4,maxCount:6}};
  if(integrated)modifier['neoforge:conditions']=[{type:'neoforge:not',value:loaded}];
  write(`data/birdsandflocks/neoforge/biome_modifier/add_${id}_spawns.json`,modifier);
  if(integrated) {
    const biome=witchcraft[id];
    write(`data/birdsandflocks/tags/worldgen/biome/witchcraft/spawns_${id}.json`,{
      replace:false,values:biome?[{id:`witchcraft:${biome}`,required:false}]:[],
    });
    // Owls remain available through eggs/commands, but receive no integrated natural spawn entry.
    if(biome)write(`data/birdsandflocks/neoforge/biome_modifier/witchcraft_${id}_spawns.json`,{
      ...modifier,biomes:`#birdsandflocks:witchcraft/spawns_${id}`,'neoforge:conditions':[loaded],
    });
  }
}
fs.writeFileSync(langPath,JSON.stringify(lang,null,2)+'\n');
console.log('Wrote twelve bird skins, flock eggs, habitats, empty death loot tables and names; removed retired feather resources.');
