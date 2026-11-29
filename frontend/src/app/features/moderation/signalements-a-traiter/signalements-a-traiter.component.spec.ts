import { ComponentFixture, TestBed } from '@angular/core/testing';

import { SignalementsATraiterComponent } from './signalements-a-traiter.component';

describe('SignalementsATraiterComponent', () => {
  let component: SignalementsATraiterComponent;
  let fixture: ComponentFixture<SignalementsATraiterComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [SignalementsATraiterComponent]
    })
    .compileComponents();
    
    fixture = TestBed.createComponent(SignalementsATraiterComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
