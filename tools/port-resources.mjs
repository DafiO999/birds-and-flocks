// Modern item definitions and native 16px egg icons, using each species' existing colors.
import fs from 'node:fs';
import {png} from './native-png.mjs';
const root='ports/common-26.1.2/src/main/resources/assets/birdsandflocks';
for(const dir of ['items','models/item','textures/item'])fs.mkdirSync(`${root}/${dir}`,{recursive:true});
for(const line of fs.readFileSync('src/main/java/dev/birdsandflocks/bird/BirdKind.java','utf8').split('\n')){
  const m=line.match(/\("([^"]+)".*?(0x[0-9A-F]+),(0x[0-9A-F]+)/);if(!m)continue;
  const [,id,base,spots]=m,colors=[Number(base),Number(spots)].map(c=>[c>>16&255,c>>8&255,c&255]);
  const widths=[0,0,1,2,3,3,4,4,5,5,5,4,4,3,0,0];
  const image=png(16,16,(x,y)=>{
    const w=widths[y];if(!w || x<8-w || x>=8+w)return [0,0,0,0];
    const edge=x===8-w || x===7+w || !widths[y-1] || !widths[y+1];
    const speck=(x*7+y*11)%19<5;
    const shade=(edge?.65:1)*(1.08-(x+y)/90);
    return [...colors[speck?1:0].map(c=>Math.min(255,Math.round(c*shade))),255];
  });
  fs.writeFileSync(`${root}/textures/item/${id}_spawn_egg.png`,image);
  fs.writeFileSync(`${root}/models/item/${id}_spawn_egg.json`,JSON.stringify({parent:'minecraft:item/generated',textures:{layer0:`birdsandflocks:item/${id}_spawn_egg`}},null,2)+'\n');
  fs.writeFileSync(`${root}/items/${id}_spawn_egg.json`,JSON.stringify({model:{type:'minecraft:model',model:`birdsandflocks:item/${id}_spawn_egg`}},null,2)+'\n');
}
console.log('Generated modern definitions and colored egg icons for every species.');
