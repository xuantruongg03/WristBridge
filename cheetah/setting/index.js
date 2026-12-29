AppSettingsPage({
  build({settingsStorage}) {
    const toggle=(key,text)=>Button({
      label:text+(settingsStorage.getItem(key)==='1'?' · Bật':' · Tắt'),
      onClick:()=>settingsStorage.setItem(key,settingsStorage.getItem(key)==='1'?'0':'1')
    })
    const selected=settingsStorage.getItem('basemap') || (settingsStorage.getItem('satellite')==='1'?'satellite':'none')
    const layer=(key,label)=>Button({
      label:(key===selected?'✓ ':'')+label, onClick:()=>{
        settingsStorage.setItem('basemap',key)
        settingsStorage.removeItem('satellite')
      }
    })
    return Section({}, [
      Text({},['Cheetah Round · Dẫn đường']),
      Text({},['Dán mã từ Bản đồ → Đồng hồ trong WristBridge. Mã chứa tọa độ. WB4 kèm mức thu phóng đã lưu trên điện thoại. Sau khi thay đổi, đóng và mở lại WristBridge trên đồng hồ.']),
      TextInput({
        label:'Mã tuyến WB4, WB3, WB2 hoặc WB1',
        placeholder:'WB4… / WB3…',
        value:settingsStorage.getItem('track')||'',
        onChange:value=>settingsStorage.setItem('track',String(value).trim())
      }),
      Text({},['Nền bản đồ · Khi chọn nền trực tuyến, Zepp gửi vùng quanh vị trí tới EOX và chuyển ảnh qua Bluetooth. Cần mạng, có thể tốn pin và dữ liệu. Mở lại WristBridge trên đồng hồ sau khi đổi.']),
      layer('day','Đường phố sáng'),
      layer('night','Đường phố tối'),
      layer('satellite','Vệ tinh EOX'),
      layer('none','Chỉ tuyến · Không tải ảnh'),
      Text({},['Mô phỏng chạy theo tuyến đã dán, không dùng GPS. Tắt trước khi đi thật.']),
      toggle('simulation','Mô phỏng'),
      Button({label:'Xóa tuyến',onClick:()=>{
        settingsStorage.removeItem('track')
        settingsStorage.removeItem('basemap')
        settingsStorage.removeItem('simulation')
        settingsStorage.removeItem('satellite')
      }}),
      Text({},['EOxCloudless https://cloudless.eox.at by EOX IT Services GmbH (Contains modified Copernicus Sentinel data 2025) · CC BY-NC-SA 4.0 · © OpenStreetMap contributors. Dùng phi thương mại.'])
    ])
  }
})
