// Widget positions use physical pixels. The canvas itself has local coordinates.
// The image, touch targets and labels share its origin and uniform scale.
export function fitScreen(info) {
  const width=info.width||454,height=info.height||454
  const size=Math.min(width,height),scale=size/454
  const dx=Math.floor((width-size)/2),dy=Math.floor((height-size)/2)
  const px=value=>Math.round(value*scale)
  function box(input) {
    const out={...input}
    for(const k of ['w','h','radius','text_size','center_x','center_y'])
      if(k in input)out[k]=px(input[k])
    if('x' in input)out.x=px(input.x)+dx
    if('y' in input)out.y=px(input.y)+dy
    return out
  }
  function brush(c){
    if(size===454)return c
    const stroke=w=>Math.max(1,px(w))
    return {
      clear(){c.clear({x:0,y:0,w:size,h:size})},
      setPaint(o){c.setPaint({color:o.color,line_width:stroke(o.line_width)})},
      drawLine(o){c.drawLine({x1:px(o.x1),y1:px(o.y1),x2:px(o.x2),y2:px(o.y2),color:o.color,line_width:stroke(o.line_width)})},
      drawCircle(o){c.drawCircle({center_x:px(o.center_x),center_y:px(o.center_y),radius:stroke(o.radius),color:o.color})},
      drawRect(o){
        const x=px(o.x),y=px(o.y),w=px(o.x+o.w)-x,h=px(o.y+o.h)-y
        c.drawRect({x,y,w,h,x1:x,y1:y,x2:x+w-1,y2:y+h-1,color:o.color})
      }
    }
  }
  return {canvasBottom:dy+size,full:{x:0,y:0,w:width,h:height},px,box,brush}
}
