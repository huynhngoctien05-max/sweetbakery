package com.example.sweetbakery;
import com.example.sweetbakery.model.*;
import com.example.sweetbakery.repository.*;
import com.example.sweetbakery.service.*;
import java.util.*;
import java.time.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.assertj.core.api.Assertions.*;
@SpringBootTest @AutoConfigureMockMvc
class FlowTest {
@Autowired MockMvc mvc;@Autowired Stock stock;@Autowired KhachHangRepository users;@Autowired SanPhamRepository cakes;
@Autowired org.springframework.jdbc.core.JdbcTemplate sql;
@Autowired org.springframework.security.crypto.password.PasswordEncoder encoder;
KhachHang admin,customer;Long partner;LocalDate today=LocalDate.now();
@BeforeEach void setup(){
admin=create(true);customer=create(false);
String name=UUID.randomUUID().toString();sql.update("insert into partner(name) values(?)",name);partner=sql.queryForObject("select id from partner where name=?",Long.class,name);}
KhachHang create(boolean manager){var u=new KhachHang();u.setEmail(UUID.randomUUID()+"@test.vn");u.manager=manager;u.setHoTen("Ngọc Tiên");u.setMatKhau(encoder.encode("TestOnly123"));u.setSoDienThoai("0123456789");return users.save(u);}
long cake(){return cakes.findAll().getFirst().getId();}
int qty(String code){return sql.queryForObject("select qty from lot where code=?",Integer.class,code);}
@Test void pages()throws Exception{
for(String path:List.of("/","/san-pham","/san-pham/"+cake(),"/gio-hang","/dang-nhap","/dang-ky","/quen-mat-khau","/tai-khoan","/tai-khoan/don-hang","/admin","/api/categories","/admin/report"))
mvc.perform(get(path).with(user(admin.getEmail()).roles("ADMIN"))).andExpect(status().isOk());
mvc.perform(get("/admin").with(user(customer.getEmail()))).andExpect(status().isForbidden());
mvc.perform(post("/admin/category").with(user(admin.getEmail()).roles("ADMIN"))).andExpect(status().isForbidden());}
@Test void fefo()throws Exception{
long p=cakes.findAll().get(1).getId();
for(int i=0;i<3;i++)stock.receive(p,partner,"T"+i,today.minusDays(3),today.plusDays(3-i),2,500,"test");
sql.update("update lot set expiry=? where code='T1'",today.minusDays(1));
assertThatThrownBy(()->stock.checkout(customer.getId(),Map.of(p,5),"Đường Hoa")).isInstanceOf(IllegalArgumentException.class);
var d=stock.checkout(customer.getId(),Map.of(p,3),"Đường Hoa");
assertThat(qty("T2")).isZero();assertThat(qty("T0")).isOne();assertThat(qty("T1")).isEqualTo(2);
String url="/tai-khoan/pdf/"+d.getId();
byte[] pdf=mvc.perform(get(url).with(user(customer.getEmail()))).andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
try(var doc=org.apache.pdfbox.Loader.loadPDF(pdf)){assertThat(new org.apache.pdfbox.text.PDFTextStripper().getText(doc)).contains("Ngọc Tiên","HÓA ĐƠN");}
mvc.perform(get(url).with(user(create(false).getEmail()))).andExpect(status().isForbidden());
stock.status(d.getId(),"Đã hủy","test");
assertThatThrownBy(()->stock.status(d.getId(),"Đã hủy","test")).isInstanceOf(IllegalArgumentException.class);
assertThat(qty("T0")).isEqualTo(2);assertThat(qty("T2")).isEqualTo(2);}
@Test void race()throws Exception{
long p=cake();stock.receive(p,partner,"LAST",today,today,1,20,"test");
try(var pool=Executors.newFixedThreadPool(2)){
var results=pool.invokeAll(List.of(buy(admin,p),buy(customer,p)));
assertThat(results.get(0).get()+results.get(1).get()).isOne();assertThat(qty("LAST")).isZero();}}
Callable<Integer> buy(KhachHang u,long p){return ()->{try{stock.checkout(u.getId(),Map.of(p,1),"Đường Hoa");return 1;}catch(IllegalArgumentException e){return 0;}};}
@Test void categoryApiAndUpload()throws Exception{
var a=user(admin.getEmail()).roles("ADMIN");String path="/api/categories";
var result=mvc.perform(post(path).with(a).with(csrf()).contentType("application/json").content("{\"name\":\"Test\"}")).andExpect(status().isCreated()).andReturn();
long id=new com.fasterxml.jackson.databind.ObjectMapper().readTree(result.getResponse().getContentAsByteArray()).get("id").asLong();
mvc.perform(get(path+"/"+id).with(a)).andExpect(status().isOk());
mvc.perform(put(path+"/"+id).with(a).with(csrf()).contentType("application/json").content("{\"name\":\"Mới\"}")).andExpect(status().isOk());
mvc.perform(multipart("/admin/product").file("image",new byte[]{42}).param("category",""+id).param("title","Test").param("price","1000").param("description","test").with(a).with(csrf())).andExpect(status().isBadRequest());
mvc.perform(delete(path+"/"+id).with(a).with(csrf())).andExpect(status().isNoContent());
mvc.perform(get(path+"/"+id).with(a)).andExpect(status().isNotFound());
if(System.getenv("OPENAI_API_KEY")==null)mvc.perform(post("/admin/ai").with(a).with(csrf())).andExpect(content().string(org.hamcrest.Matchers.containsString("OPENAI_API_KEY")));}
@Test void sessionCheckout()throws Exception{
long p=cakes.findAll().get(3).getId();stock.receive(p,partner,"BUY",today,today,3,22,"test");
var session=new org.springframework.mock.web.MockHttpSession();
mvc.perform(post("/gio-hang/them/"+p).session(session).with(csrf())).andExpect(status().is3xxRedirection());
mvc.perform(post("/dang-nhap").param("email",customer.getEmail()).param("matKhau","TestOnly123").session(session).with(csrf())).andExpect(redirectedUrl("/"));
mvc.perform(get("/thanh-toan").session(session)).andExpect(status().isOk());
mvc.perform(post("/thanh-toan").session(session).param("diaChi","123 Đường Hoa").with(csrf())).andExpect(redirectedUrl("/don-hang-thanh-cong"));
mvc.perform(get("/don-hang-thanh-cong").session(session)).andExpect(status().isOk());
mvc.perform(get("/tai-khoan/don-hang").session(session)).andExpect(status().isOk());
assertThat(qty("BUY")).isEqualTo(2);
long id=(Long)session.getAttribute("donHangVuaDat");
for(String next:List.of("Đã xác nhận","Đang giao","Hoàn thành"))stock.status(id,next,"test");
mvc.perform(get("/admin/report").with(user(admin.getEmail()).roles("ADMIN"))).andExpect(model().attribute("total",cakes.findById(p).orElseThrow().getGia()));
mvc.perform(post("/dang-xuat").session(session).with(csrf())).andExpect(status().is3xxRedirection());
assertThat(session.isInvalid()).isTrue();}
@Test void expiredAndWaste(){
long p=cakes.findAll().get(4).getId();stock.receive(p,partner,"OLD",today.minusDays(2),today,4,22,"test");
sql.update("update lot set expiry=? where code='OLD'",today.minusDays(1));
assertThatThrownBy(()->stock.checkout(customer.getId(),Map.of(p,1),"Đường Hoa")).isInstanceOf(IllegalArgumentException.class);
long lot=sql.queryForObject("select id from lot where code='OLD'",Long.class);
assertThatThrownBy(()->stock.discard(lot,5,"Tiêu hủy","admin")).isInstanceOf(IllegalArgumentException.class);
stock.discard(lot,4,"Tiêu hủy","admin");assertThat(qty("OLD")).isZero();}
}
