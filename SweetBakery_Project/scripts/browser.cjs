// Browser smoke test. Run only with the disposable H2 instance in test-web.sh.
const { chromium } = require("playwright");
const assert = require("node:assert/strict");
const { randomUUID } = require("node:crypto");

async function main() {
  const browser = await chromium.launch({executablePath: process.env.CHROMIUM_PATH || undefined});
  try {
    const baseURL = "http://127.0.0.1:" + Number(process.env.SB_WEB_PORT);
    const page = await browser.newPage({baseURL});
    page.setDefaultTimeout(10000);
    const errors = [];
    page.on("pageerror", e => errors.push(e.message));
    page.on("response", r => {if(r.status() >= 500) errors.push(r.url());});
    page.on("dialog", dialog => dialog.accept());
    await page.route("https://**/*", route => route.abort());
    const form = path => page.locator('form[action="' + path + '"]').first();
    const fill = async (root, data) => {
      for (const [name,value] of Object.entries(data)) await root.locator('[name="'+name+'"]').fill(value);
    };
    const check = async path => {
      const res = await page.goto(path);
      assert.equal(res.status(),200,path);
      for (const width of [390,1366]) {
        await page.setViewportSize({width,height:850});
        await page.waitForTimeout(300);
        const actual=await page.evaluate(()=>document.documentElement.scrollWidth);
        if(actual>width) errors.push(path+" overflow "+actual+" at "+width);
      }
      console.log("OK",path,await page.title());
    };
    const click = async locator => {
      await Promise.all([page.waitForNavigation(),locator.click()]);
    };
    await check("/");
    await page.goto("/thanh-toan");
    assert.match(page.url(),/dang-nhap/);
    await check("/dang-nhap");
    await fill(page,{email:process.env.ADMIN_EMAIL,matKhau:process.env.ADMIN_PASSWORD});
    await click(form("/dang-nhap").locator("button"));
    await check("/admin");
    const category=form("/admin/category");
    const group="Test-"+randomUUID();
    await fill(category,{name:group});
    await click(category.locator("button"));
    const edit=page.locator('#category form').filter({has:page.locator('input[value="'+group+'"]')});
    await fill(edit,{name:group+" edit"});
    await click(edit.locator("button").filter({hasText:"Lưu"}));
    const updated=page.locator('#category form').filter({has:page.locator('input[value="'+group+' edit"]')});
    await click(updated.locator('button[name=remove]'));
    assert.equal(await updated.count(),0);
    const partner=form("/admin/partner");
    await fill(partner,{name:"Test-"+randomUUID()});
    await click(partner.locator("button"));
    const receive=form("/admin/receive");
    const product=await receive.locator('[name="product"]').inputValue();
    const date=offset=>new Date(Date.now()+offset*86400000).toISOString().slice(0,10);
    const code=randomUUID();
    await fill(receive,{code,made:date(-1),expiry:date(2),qty:"5",cost:"100"});
    await click(receive.locator("button"));
    await page.getByText(code,{exact:false}).first().waitFor();
    const issue=page.locator('form[action="/admin/discard"]').filter({hasText:code});
    await fill(issue,{qty:"1"});
    await issue.locator("select").selectOption({label:"Hư hỏng"});
    await click(issue.locator("button"));
    assert.match(await issue.innerText(),/tồn 4/);
    await check("/admin/report");
    for(const period of ["week","month","year","day"]){
      await page.selectOption("[name=period]",period);
      await click(page.locator("button").filter({hasText:"Lọc"}));
      assert.ok(await page.evaluate(()=>Chart.getChart("chart").data.labels.length));
    }
    await click(form("/dang-xuat").locator("button"));
    await check("/quen-mat-khau");
    await check("/dang-ky");
    const email=randomUUID()+"@example.invalid",matKhau=randomUUID();
    await fill(page,{email,matKhau,hoTen:"Khách thử",soDienThoai:"0900000000",xacNhanMatKhau:matKhau});
    await click(form("/dang-ky").locator("button"));
    await fill(page,{email,matKhau});
    await click(form("/dang-nhap").locator("button"));
    await check("/tai-khoan");
    await fill(form("/tai-khoan"),{name:"Tên mới",phone:"0900000001",birthday:"2000-01-01"});
    await click(form("/tai-khoan").locator("button"));
    assert.equal(await page.locator("[name=name]").inputValue(),"Tên mới");
    await fill(form("/tai-khoan/feedback"),{message:"Liên hệ thử"});
    await click(form("/tai-khoan/feedback").locator("button"));
    await page.getByText("Đã gửi phản hồi").waitFor();
    await check("/san-pham");
    await page.selectOption("[name=sapXep]","gia-tang");
    await click(page.locator("form.catalog-filter button"));
    assert.match(page.url(),/gia-tang/);
    await check("/san-pham/"+product);
    await click(page.locator(".buy-form button"));
    await check("/gio-hang");
    await page.fill('[name="soLuong_'+product+'"]',"2");
    await click(page.locator(".button-outline"));
    assert.equal(await page.locator('[name="soLuong_'+product+'"]').inputValue(),"2");
    await click(page.locator(".remove-button"));
    assert.equal(await page.locator(".remove-button").count(),0);
    await page.goto("/san-pham/"+product);
    await click(page.locator(".buy-form button"));
    await check("/thanh-toan");
    await page.fill("[name=diaChi]","123 Đường Hoa");
    await click(form("/thanh-toan").locator("button"));
    assert.match(page.url(),/don-hang-thanh-cong/);
    await check("/don-hang-thanh-cong");
    await check("/tai-khoan/don-hang");
    const [pdf]=await Promise.all([page.waitForEvent("download"),page.getByText("Tải hóa đơn PDF").click()]);
    assert.match(pdf.suggestedFilename(),/\.pdf$/);
    await click(page.getByText("Hủy đơn",{exact:true}));
    assert.equal(await page.locator(".order-status").innerText(),"Đã hủy");
    assert.equal((await page.goto("/admin")).status(),403);
    assert.equal((await page.goto("/san-pham/99999999")).status(),404);
    assert.deepEqual(errors,[]);
    console.log("Checkout, cancellation, PDF, access control and responsive checks passed");
  } finally { await browser.close(); }
}
main().catch(error=>{console.error(error);process.exitCode=1;});
