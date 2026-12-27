AppSettingsPage({
  build({settingsStorage}) {
    const toggle=(key,text)=>Button({
      label:text+(settingsStorage.getItem(key)==='1'?' · Bật':' · Tắt'),
      onClick:()=>settingsStorage.setItem(key,settingsStorage.getItem(key)==='1'?'0':'1')
    })
    return Section({}, [
      Text({},['Cheetah Round · Dẫn đường']),
      Text({},['Dán mã từ Bản đồ → Đồng hồ trong WristBridge. Mã chứa tọa độ. Sau khi thay đổi, đóng và mở lại WristBridge trên đồng hồ.']),
      TextInput({
        label:'Mã tuyến WB3, WB2 hoặc WB1',
        placeholder:'WB3…',
        value:settingsStorage.getItem('track')||'',
        onChange:value=>settingsStorage.setItem('track',String(value).trim())
      }),
      Text({},['Bật vệ tinh để Zepp gửi vùng bản đồ quanh vị trí tới EOX và chuyển ảnh qua Bluetooth. Cần mạng, có thể tốn pin và dữ liệu. Khi tắt, chỉ vẽ tuyến.']),
      toggle('satellite','Vệ tinh EOX'),
      Text({},['Mô phỏng chạy theo tuyến đã dán, không dùng GPS. Tắt trước khi đi thật.']),
      toggle('simulation','Mô phỏng'),
      Button({label:'Xóa tuyến',onClick:()=>{
        settingsStorage.removeItem('track')
        settingsStorage.removeItem('simulation')
        settingsStorage.removeItem('satellite')
      }}),
      Text({},['EOxCloudless https://cloudless.eox.at by EOX IT Services GmbH (Contains modified Copernicus Sentinel data 2025) · CC BY-NC-SA 4.0 · © OpenStreetMap contributors. Dùng phi thương mại.'])
    ])
  }
})
