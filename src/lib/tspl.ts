export type PrintConfig={width:number;height:number;gap:number};
export function makeTspl(canvas:HTMLCanvasElement,cfg:PrintConfig){
 const w=Math.round(cfg.width*8),h=Math.round(cfg.height*8),ctx=canvas.getContext('2d',{willReadFrequently:true})!;
 const tmp=document.createElement('canvas');tmp.width=w;tmp.height=h;const t=tmp.getContext('2d',{willReadFrequently:true})!;
 t.fillStyle='#fff';t.fillRect(0,0,w,h);t.drawImage(canvas,0,0,w,h);const data=t.getImageData(0,0,w,h).data;const bytes=new Uint8Array(Math.ceil(w/8)*h);const row=Math.ceil(w/8);
 for(let y=0;y<h;y++)for(let x=0;x<w;x++){const i=(y*w+x)*4;const lum=0.299*data[i]+0.587*data[i+1]+0.114*data[i+2];if(lum<175)bytes[y*row+(x>>3)]|=0x80>>(x&7);}
 const hex=Array.from(bytes,b=>b.toString(16).padStart(2,'0')).join('').toUpperCase();
 const header=`SIZE ${cfg.width} mm,${cfg.height} mm\r\nGAP ${cfg.gap} mm,0 mm\r\nDIRECTION 1\r\nCLS\r\nBITMAP 0,0,${row},${h},0,`;
 return header+hex+'\r\nPRINT 1,1\r\n';
}
